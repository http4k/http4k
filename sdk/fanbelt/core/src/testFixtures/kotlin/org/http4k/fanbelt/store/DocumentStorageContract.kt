package org.http4k.fanbelt.store

import com.natpryce.hamkrest.absent
import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import com.natpryce.hamkrest.has
import com.natpryce.hamkrest.throws
import org.http4k.fanbelt.bus.Topic
import org.http4k.fanbelt.job.JobRow
import org.http4k.fanbelt.job.JobTrace
import org.http4k.fanbelt.job.jobs
import org.http4k.fanbelt.tenancy.Tenant
import org.http4k.fanbelt.tenancy.TenantId
import org.junit.jupiter.api.Test
import java.time.Instant.EPOCH
import java.util.concurrent.CountDownLatch
import kotlin.concurrent.thread

/**
 * What every document storage promises, beyond paging, locks and tenant SQL, which have their own contracts.
 */
abstract class DocumentStorageContract {
    abstract val storage: DocumentStorage

    private fun unrecorded() = TenantId.of("t-${System.nanoTime()}")

    private fun Tenants.notes(tenant: TenantId): Table<RowId, Note> = tenantTables(tenant)(notes)

    private fun <R> writing(tenant: TenantId, block: (Table<RowId, Note>) -> R) = storage.write { block(it.notes(tenant)) }

    private fun <R> reading(tenant: TenantId, block: (Table<RowId, Note>) -> R) = storage.read { block(it.notes(tenant)) }

    private fun note(id: String, size: Int = 1) = Note(RowId.of(id), "topic", null, size)

    private fun Tenants.listedEverywhere() = globalTables()(listed, Note::class) { id: RowId -> TenantId.of(id.value.substringBefore('.')) }

    @Test
    fun `a tenant sees only its own rows`() {
        val mine = storage.newTenant()
        val theirs = storage.newTenant()
        writing(mine) { it.insert(note("n1")) }
        writing(theirs) { it.insert(note("n2")) }

        assertThat(reading(mine) { it.get(RowId.of("n2")) }, absent())
        assertThat(reading(mine) { table -> table.page().items.map { it.id.value } }, equalTo(listOf("n1")))
        assertThat(reading(mine) { it.count() }, equalTo(1))
    }

    @Test
    fun `a write belongs to one tenant`() {
        val first = storage.newTenant()
        val second = storage.newTenant()

        assertThat({ storage.write { tenants -> tenants.notes(first).insert(note("n1")); tenants.notes(second).insert(note("n2")) } }, throws<Exception>())
        assertThat(reading(first) { it.count() }, equalTo(0))
        assertThat(reading(second) { it.count() }, equalTo(0))
    }

    @Test
    fun `a read can't write`() {
        val tenant = storage.newTenant()
        writing(tenant) { it.insert(note("n1")) }

        assertThat({ reading(tenant) { it.insert(note("n2")) } }, throws<Exception>())
        assertThat({ reading(tenant) { table -> table.update(RowId.of("n1")) { it.copy(size = 2) } } }, throws<Exception>())
        assertThat({ reading(tenant) { it.delete(RowId.of("n1")) } }, throws<Exception>())
        assertThat(reading(tenant) { table -> table.page().items.map { it.id.value to it.size } }, equalTo(listOf("n1" to 1)))
    }

    @Test
    fun `a write that throws changes nothing`() {
        val tenant = storage.newTenant()
        writing(tenant) { it.insert(note("n1")) }

        assertThat({
            writing(tenant) { table ->
                table.insert(note("n2"))
                table.update(RowId.of("n1")) { it.copy(size = 2) }
                table.delete(RowId.of("n1"))
                error("the work failed")
            }
        }, throws<IllegalStateException>())
        assertThat(reading(tenant) { table -> table.page().items.map { it.id.value to it.size } }, equalTo(listOf("n1" to 1)))
    }

    @Test
    fun `a global table's page runs over every tenant's rows, oldest first`() {
        val run = System.nanoTime()
        val first = storage.newTenant()
        val second = storage.newTenant()
        val insert =
            { tenant: TenantId, id: String -> storage.write { it.tenantTables(tenant)<RowId, Note>(listed).insert(note("$tenant.$id")) } }
        insert(first, "$run-a")
        insert(second, "$run-b")
        insert(first, "$run-c")

        val pages = generateSequence(storage.read { it.listedEverywhere().page(limit = 2) }) { rows ->
            rows.next?.let { next -> storage.read { it.listedEverywhere().page(after = next, limit = 2) } }
        }

        assertThat(pages.flatMap { it.items }.map { it.id.value.substringAfter('.') }.filter { it.startsWith("$run-") }.toList(), equalTo(listOf("$run-a", "$run-b", "$run-c")))
    }

    @Test
    fun `a global table's page filters and orders as a page in one tenant does`() {
        val topic = "run-${System.nanoTime()}"
        val first = storage.newTenant()
        val second = storage.newTenant()
        val insert = { tenant: TenantId, id: String, size: Int ->
            storage.write {
                it.tenantTables(tenant)<RowId, Note>(listed).insert(Note(RowId.of("$tenant.$id"), topic, null, size))
            }
        }
        insert(first, "a", 2)
        insert(second, "b", 3)
        insert(first, "c", 1)
        insert(second, "d", 9)

        val ids = { where: Where<Note>, order: Order<Note> -> storage.read { it.listedEverywhere().page(where, order) }.map { it.id.value.substringAfter('.') } }

        assertThat(ids((Note::topic eq topic) and (Note::size lt 5), Order.Newest), equalTo(listOf("c", "b", "a")))
        assertThat(ids(Note::topic eq topic, descending(Note::size)), equalTo(listOf("d", "b", "a", "c")))
    }

    @Test
    fun `the tenants table has each tenant's row, read across tenants and written by that tenant's own write`() {
        val first = unrecorded()
        val second = unrecorded()
        storage.write { it.globalTables().tenants().insert(Tenant(first, EPOCH)) }
        storage.write { it.globalTables().tenants().insert(Tenant(second, EPOCH)) }
        storage.write { it.globalTables().tenants().update(second) { tenant -> tenant.copy(created = EPOCH.plusSeconds(1)) } }

        val mine = Tenant::id oneOf setOf(first, second)
        assertThat(storage.read { it.globalTables().tenants().page(mine).items }, equalTo(listOf(Tenant(first, EPOCH), Tenant(second, EPOCH.plusSeconds(1)))))
        assertThat(storage.read { it.globalTables().tenants().count(mine) }, equalTo(2))
        assertThat(storage.read { it.globalTables().tenants().get(first) }, equalTo(Tenant(first, EPOCH)))
        assertThat(
            storage.read { it.tenantTables(first)<TenantId, Tenant>(Tenants.TABLE).get(first) },
            equalTo(Tenant(first, EPOCH))
        )

        storage.write { it.globalTables().tenants().delete(first) }
        assertThat(storage.read { it.globalTables().tenants().get(first) }, absent())

        val third = unrecorded()
        assertThat({ storage.write { it.globalTables().tenants().insert(Tenant(third, EPOCH)); it.globalTables().tenants().insert(Tenant(unrecorded(), EPOCH)) } }, throws<Exception>())
        assertThat(storage.read { it.globalTables().tenants().get(third) }, absent())
    }

    @Test
    fun `deleting where deletes the tenant's rows that match, and nothing else`() {
        val mine = storage.newTenant()
        val theirs = storage.newTenant()
        writing(mine) { listOf("n1" to "a", "n2" to "b", "n3" to "a").forEach { (id, topic) -> it.insert(Note(RowId.of(id), topic, null, 1)) } }
        writing(theirs) { it.insert(Note(RowId.of("n1"), "a", null, 1)) }

        writing(mine) { it.delete(Note::topic eq "a") }
        assertThat(reading(mine) { it.page().items.map(Note::id) }, equalTo(ids("n2")))

        writing(mine) { it.delete(everything()) }
        assertThat(reading(mine) { it.page().items }, equalTo(emptyList()))
        assertThat(reading(theirs) { it.page().items.map(Note::id) }, equalTo(ids("n1")))
    }

    @Test
    fun `a global table's delete where deletes the matching rows of one tenant, and fails for rows in two`() {
        val run = "run-${System.nanoTime()}"
        val first = storage.newTenant()
        val second = storage.newTenant()
        storage.write { it.tenantTables(first)<RowId, Note>(listed).insert(Note(RowId.of("$first.a"), run, "first", 1)) }
        storage.write { it.tenantTables(first)<RowId, Note>(listed).insert(Note(RowId.of("$first.b"), run, null, 1)) }
        storage.write { it.tenantTables(second)<RowId, Note>(listed).insert(Note(RowId.of("$second.c"), run, null, 1)) }

        storage.write { it.listedEverywhere().delete((Note::topic eq run) and (Note::author eq "first")) }
        assertThat({ storage.write { it.listedEverywhere().delete(Note::topic eq run) } }, throws<Exception>())

        assertThat(storage.read { it.listedEverywhere().page(Note::topic eq run).items.map { it.id.value.substringAfter('.') } }, equalTo(listOf("b", "c")))
    }

    @Test
    fun `deleting a tenant's record deletes its rows in every table, and its recorded jobs`() {
        val gone = storage.newTenant()
        val kept = storage.newTenant()
        listOf(gone, kept).forEach { tenant ->
            writing(tenant) { it.insert(note("n1")) }
            storage.write { it.tenantTables(tenant)<RowId, Note>(listed).insert(note("$tenant.n2")) }
            storage.write { it.globalTables().jobs().insert(JobRow(Topic.of("@charge/$tenant/42"))) }
        }

        storage.write { it.globalTables().tenants().delete(gone) }

        val rows = { tenant: TenantId ->
            storage.read { tenants ->
                listOf(
                    tenants.notes(tenant).count(),
                    tenants.tenantTables(tenant)<RowId, Note>(listed).count(),
                    tenants.globalTables().jobs().count(JobRow::id eq Topic.of("@charge/$tenant/42")),
                )
            }
        }
        assertThat(rows(gone), equalTo(listOf(0, 0, 0)))
        assertThat(rows(kept), equalTo(listOf(1, 1, 1)))
    }

    @Test
    fun `a recorded job keeps the trace of the request that named it`() {
        val tenant = storage.newTenant()
        val job = JobRow(Topic.of("@charge/$tenant/42"), trace = JobTrace("0af7651916cd43dd8448eb211c80319c", "b7ad6b7169203331", sampled = true))

        storage.write { it.globalTables().jobs().insert(job) }

        assertThat(storage.read { it.globalTables().jobs().get(job.id) }, equalTo(job))
    }

    @Test
    fun `a row for a tenant that doesn't exist is refused, in its tables and its recorded jobs`() {
        val ghost = unrecorded()
        val missing = has(TenantNotFound::tenant, equalTo(ghost))

        assertThat({ storage.write { it.notes(ghost).insert(note("n1")) } }, throws(missing))
        assertThat({ storage.write { it.globalTables().jobs().insert(JobRow(Topic.of("@charge/$ghost/42"))) } }, throws(missing))

        storage.recordTenant(ghost)
        assertThat(storage.read { it.notes(ghost).count() }, equalTo(0))
        assertThat(storage.read { it.globalTables().jobs().count(JobRow::id eq Topic.of("@charge/$ghost/42")) }, equalTo(0))
    }

    @Test
    fun `concurrent writes to one row lose no update`() {
        val tenant = storage.newTenant()
        writing(tenant) { it.insert(note("n1", size = 0)) }
        val start = CountDownLatch(1)

        val writers = (1..10).map {
            thread {
                start.await()
                writing(tenant) { table -> table.update(RowId.of("n1")) { it.copy(size = it.size + 1) } }
            }
        }
        start.countDown()
        writers.forEach(Thread::join)

        assertThat(reading(tenant) { it.get(RowId.of("n1"))?.size }, equalTo(10))
    }

    @Test
    fun `an update or delete of a missing row changes nothing`() {
        val tenant = storage.newTenant()
        writing(tenant) { it.insert(note("n1")) }

        writing(tenant) { table ->
            table.update(RowId.of("n2")) { it.copy(size = 2) }
            table.delete(RowId.of("n3"))
        }

        assertThat(reading(tenant) { table -> table.page().items.map { it.id.value to it.size } }, equalTo(listOf("n1" to 1)))
    }
}
