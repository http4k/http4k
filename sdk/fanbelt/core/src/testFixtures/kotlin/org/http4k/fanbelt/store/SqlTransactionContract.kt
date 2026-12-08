package org.http4k.fanbelt.store

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import com.natpryce.hamkrest.throws
import org.http4k.events.Events
import org.http4k.fanbelt.tenancy.TenantId
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.sql.SQLException
import javax.sql.DataSource
import kotlin.concurrent.thread

/**
 * How a storage runs its transactions on a SQL database: a read is read-only, and sees one snapshot.
 */
abstract class SqlTransactionContract(private val sql: SqlTestDatabase) {
    abstract fun storage(dataSource: DataSource, database: SqlDatabase, events: Events): DocumentStorage

    private val acme = TenantId.of("acme-${System.nanoTime()}")
    private val storage by lazy { storage(sql.dataSource(), sql.database) {} }

    @BeforeEach
    fun tenantsExist() {
        storage.recordTenant(acme)
    }

    @Test
    fun `a read can't write, even through SQL`() {
        assertThat({
            storage.read { tenants ->
                tenants.tenantTables(acme).sql { it.connection.createStatement().use { statement -> statement.executeUpdate("DELETE FROM notes WHERE tenant = 'nobody'") } }
            }
        }, throws<SQLException>())
    }

    @Test
    fun `a read sees one snapshot, whatever commits while it runs`() {
        val id = RowId.of("s1")
        storage.write { it.tenantTables(acme)<RowId, Note>(notes).insert(Note(id, "before", null, 1)) }

        val seen = storage.read { tenants ->
            val table = tenants.tenantTables(acme)<RowId, Note>(notes)
            val first = table.get(id)?.topic
            thread { storage.write { it.tenantTables(acme)<RowId, Note>(notes).update(id) { note -> note.copy(topic = "after") } } }.join()
            first to table.get(id)?.topic
        }

        assertThat(seen, equalTo("before" to "before"))
        assertThat(storage.read { it.tenantTables(acme)<RowId, Note>(notes).get(id)?.topic }, equalTo("after"))
    }
}
