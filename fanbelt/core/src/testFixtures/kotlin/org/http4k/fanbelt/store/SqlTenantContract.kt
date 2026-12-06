package org.http4k.fanbelt.store

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import com.natpryce.hamkrest.throws
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import org.http4k.fanbelt.tenancy.TenantId
import org.junit.jupiter.api.Test
import java.sql.Connection
import java.util.concurrent.CopyOnWriteArrayList
import javax.sql.DataSource

/**
 * How a storage names its tenant to a SQL database: the tenant is cleared when the transaction ends, so a pooled connection never carries it into the next one.
 */
abstract class SqlTenantContract(private val sql: SqlTestDatabase) {
    abstract fun storage(dataSource: DataSource, database: SqlDatabase): DocumentStorage

    private val acme = TenantId.of("acme-${System.nanoTime()}")

    @Test
    fun `the tenant is cleared when the transaction commits`() {
        val database = Recording(sql.database)

        storage(sql.dataSource(), database).write { it.tables(acme).sql { } }

        assertThat(database.calls, equalTo(listOf("bind ${acme.value}", "unbind")))
    }

    @Test
    fun `the tenant is cleared when the transaction rolls back`() {
        val database = Recording(sql.database)

        assertThat({ storage(sql.dataSource(), database).write { it.tables(acme).sql { error("failed") } } }, throws<IllegalStateException>())

        assertThat(database.calls, equalTo(listOf("bind ${acme.value}", "unbind")))
    }

    @Test
    fun `a connection whose tenant can't be cleared is discarded, and the committed write stands`() {
        val opened = CountingDataSource(sql.dataSource())
        HikariDataSource(HikariConfig().apply { dataSource = opened; maximumPoolSize = 1 }).use { pool ->
            storage(pool, Uncleared(sql.database)).write { tenants ->
                tenants.tables(acme)<RowId, Note>(notes).insert(Note(RowId.of("n1"), "kept", null, 1))
                tenants.tables(acme).sql { }
            }

            val kept = storage(pool, sql.database).read { it.tables(acme)<RowId, Note>(notes).get(RowId.of("n1")) }

            assertThat(kept?.topic, equalTo("kept"))
            assertThat(opened.opened, equalTo(2))
        }
    }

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
}
