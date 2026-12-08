package org.http4k.fanbelt.store

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.fanbelt.tenancy.TenantId
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit.SECONDS
import java.util.concurrent.atomic.AtomicInteger
import javax.sql.DataSource

/**
 * How a storage's writes lock in a SQL database, with the database's own write locking: one tenant's writes queue, and tenants never wait on each other.
 */
abstract class SqlWritesContract(private val sql: SqlTestDatabase) {
    abstract fun storage(dataSource: DataSource, database: SqlDatabase): DocumentStorage

    private val storage by lazy { storage(sql.dataSource(), sql.database) }
    private val acme = TenantId.of("acme-${System.nanoTime()}")
    private val globex = TenantId.of("globex-${System.nanoTime()}")

    @BeforeEach
    fun tenantsExist() {
        listOf(acme, globex).forEach(storage::recordTenant)
    }

    @Test
    fun `concurrent writes to one tenant queue rather than retry, and none is lost`() {
        storage.write { it.tenantTables(acme)<RowId, Note>(notes).insert(Note(RowId.of("counter"), "count", null, 0)) }
        val writers = Executors.newFixedThreadPool(16)

        val attempts = AtomicInteger()

        val outcomes = (1..50).map {
            writers.submit<Result<Unit>> {
                runCatching {
                    storage.write {
                        attempts.incrementAndGet()
                        it.tenantTables(acme)<RowId, Note>(notes).update(RowId.of("counter")) { note -> note.copy(size = note.size + 1) }
                    }
                }
            }
        }.map { it.get(60, SECONDS) }
        writers.shutdown()

        assertThat(outcomes.count { it.isFailure }, equalTo(0))
        assertThat(attempts.get(), equalTo(50))
        assertThat(storage.read { it.tenantTables(acme)<RowId, Note>(notes).get(RowId.of("counter")) }?.size, equalTo(50))
    }

    @Test
    fun `writes in different tenants never make each other retry`() {
        val bothRead = CyclicBarrier(2)
        val writers = Executors.newFixedThreadPool(2)

        val attempts = listOf(acme, globex).map { tenant ->
            writers.submit<Int> {
                var attempt = 0
                storage.write { tenants ->
                    val table = tenants.tenantTables(tenant)<RowId, Note>(notes)
                    table.page(where = Note::topic eq "scan")
                    if (attempt++ == 0) bothRead.await(10, SECONDS)
                    table.insert(Note(RowId.of("n"), "scan", null, 1))
                }
                attempt
            }
        }.map { it.get(60, SECONDS) }
        writers.shutdown()

        assertThat(attempts, equalTo(listOf(1, 1)))
        assertThat(listOf(acme, globex).map { tenant -> storage.read { it.tenantTables(tenant)<RowId, Note>(notes).page().items.size } }, equalTo(listOf(1, 1)))
    }
}
