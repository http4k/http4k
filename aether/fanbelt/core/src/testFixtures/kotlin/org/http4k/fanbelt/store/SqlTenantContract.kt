package org.http4k.fanbelt.store

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import com.natpryce.hamkrest.throws
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import org.http4k.events.Event
import org.http4k.events.Events
import org.http4k.fanbelt.tenancy.TenantId
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Proxy
import java.sql.Connection
import java.sql.SQLException
import java.util.concurrent.CopyOnWriteArrayList
import javax.sql.DataSource

/**
 * How a storage names its tenant to a SQL database: the tenant is cleared when the transaction ends, so a pooled connection never carries it into the next one.
 */
abstract class SqlTenantContract(private val sql: SqlTestDatabase) {
    abstract fun storage(dataSource: DataSource, database: SqlDatabase, events: Events): DocumentStorage

    private val acme = TenantId.of("acme-${System.nanoTime()}")

    @BeforeEach
    fun acmeExists() {
        storage(sql.dataSource(), sql.database) {}.recordTenant(acme)
    }

    @Test
    fun `the tenant is cleared when the transaction commits`() {
        val database = Recording(sql.database)

        storage(sql.dataSource(), database) {}.write { it.tablesFor(acme).sql { } }

        assertThat(database.calls, equalTo(listOf("bind ${acme.value}", "unbind")))
    }

    @Test
    fun `a tenant's tables bind the tenant once, however many SQL blocks they run`() {
        val database = Recording(sql.database)

        storage(sql.dataSource(), database) {}.write { tenants -> tenants.tablesFor(acme).run { sql { }; sql { } } }

        assertThat(database.calls, equalTo(listOf("bind ${acme.value}", "unbind")))
    }

    @Test
    fun `the tenant is cleared when the transaction rolls back`() {
        val database = Recording(sql.database)

        assertThat({ storage(sql.dataSource(), database) {}.write { it.tablesFor(acme).sql { error("failed") } } }, throws<IllegalStateException>())

        assertThat(database.calls, equalTo(listOf("bind ${acme.value}", "unbind")))
    }

    @Test
    fun `a connection whose tenant can't be cleared is discarded and reported, and the committed write stands`() {
        val opened = CountingDataSource(sql.dataSource())
        val reported = CopyOnWriteArrayList<Event>()
        HikariDataSource(HikariConfig().apply { dataSource = opened; maximumPoolSize = 1 }).use { pool ->
            storage(pool, Uncleared(sql.database)) { reported += it }.write { tenants ->
                tenants.tablesFor(acme)<RowId, Note>(notes).insert(Note(RowId.of("n1"), "kept", null, 1))
                tenants.tablesFor(acme).sql { }
            }

            val kept = storage(pool, sql.database) {}.read { it.tablesFor(acme)<RowId, Note>(notes).get(RowId.of("n1")) }

            assertThat(kept?.topic, equalTo("kept"))
            assertThat(opened.opened, equalTo(2))
            assertThat(reported.discarded(), equalTo(listOf("can't clear the tenant")))
        }
    }

    @Test
    fun `a connection that fails to close after a commit is reported, and the write stands`() {
        val reported = CopyOnWriteArrayList<Event>()

        storage(CloseFailsAfterCommit(sql.dataSource()), sql.database) { reported += it }
            .write { it.tablesFor(acme)<RowId, Note>(notes).insert(Note(RowId.of("n2"), "kept", null, 1)) }

        val kept = storage(sql.dataSource(), sql.database) {}.read { it.tablesFor(acme)<RowId, Note>(notes).get(RowId.of("n2")) }
        assertThat(kept?.topic, equalTo("kept"))
        assertThat(reported.discarded(), equalTo(listOf("can't close")))
    }

    private fun List<Event>.discarded() = filterIsInstance<StorageConnectionDiscarded>().map { it.cause.message }

    private class Recording(private val real: SqlDatabase) : SqlDatabase by real {
        val calls = CopyOnWriteArrayList<String>()

        override fun bind(connection: Connection, tenant: TenantId) {
            real.bind(connection, tenant)
            calls += "bind ${tenant.value}"
        }

        override fun unbind(connection: Connection) {
            real.unbind(connection)
            calls += "unbind"
        }
    }

    private class Uncleared(real: SqlDatabase) : SqlDatabase by real {
        override fun unbind(connection: Connection) = error("can't clear the tenant")
    }

    private class CloseFailsAfterCommit(private val real: DataSource) : DataSource by real {
        override fun getConnection(): Connection = closeFailsAfterCommit(real.connection)

        override fun getConnection(username: String?, password: String?): Connection = closeFailsAfterCommit(real.getConnection(username, password))

        private fun closeFailsAfterCommit(connection: Connection): Connection {
            var committed = false
            return Proxy.newProxyInstance(Connection::class.java.classLoader, arrayOf(Connection::class.java)) { _, method, args ->
                if (method.name == "commit") committed = true
                val result = try {
                    method.invoke(connection, *(args ?: emptyArray()))
                } catch (e: InvocationTargetException) {
                    throw e.targetException
                }
                if (method.name == "close" && committed) throw SQLException("can't close")
                result
            } as Connection
        }
    }
}
