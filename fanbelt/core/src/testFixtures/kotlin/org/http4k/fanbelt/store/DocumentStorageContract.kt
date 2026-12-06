package org.http4k.fanbelt.store

import com.natpryce.hamkrest.absent
import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import com.natpryce.hamkrest.throws
import org.http4k.fanbelt.tenancy.TenantId
import org.junit.jupiter.api.Test
import java.util.concurrent.CountDownLatch
import kotlin.concurrent.thread

/**
 * What every document storage promises, beyond paging, locks and tenant SQL, which have their own contracts.
 */
abstract class DocumentStorageContract {
    abstract val storage: DocumentStorage

    private fun newTenant() = TenantId.of("t-${System.nanoTime()}")

    private fun Tenants.notes(tenant: TenantId): Table<RowId, Note> = tables(tenant)(notes)

    private fun <R> writing(tenant: TenantId, block: (Table<RowId, Note>) -> R) = storage.write { block(it.notes(tenant)) }

    private fun <R> reading(tenant: TenantId, block: (Table<RowId, Note>) -> R) = storage.read { block(it.notes(tenant)) }

    private fun note(id: String, size: Int = 1) = Note(RowId.of(id), "topic", null, size)

    @Test
    fun `a tenant sees only its own rows`() {
        val mine = newTenant()
        val theirs = newTenant()
        writing(mine) { it.insert(note("n1")) }
        writing(theirs) { it.insert(note("n2")) }

        assertThat(reading(mine) { it.get(RowId.of("n2")) }, absent())
        assertThat(reading(mine) { table -> table.page().items.map { it.id.value } }, equalTo(listOf("n1")))
        assertThat(reading(mine) { it.count() }, equalTo(1))
    }

    @Test
    fun `a write belongs to one tenant`() {
        val first = newTenant()
        val second = newTenant()

        assertThat({ storage.write { tenants -> tenants.notes(first).insert(note("n1")); tenants.notes(second).insert(note("n2")) } }, throws<Exception>())
        assertThat(reading(first) { it.count() }, equalTo(0))
        assertThat(reading(second) { it.count() }, equalTo(0))
    }

    @Test
    fun `a read can't write`() {
        val tenant = newTenant()
        writing(tenant) { it.insert(note("n1")) }

        assertThat({ reading(tenant) { it.insert(note("n2")) } }, throws<Exception>())
        assertThat({ reading(tenant) { table -> table.update(RowId.of("n1")) { it.copy(size = 2) } } }, throws<Exception>())
        assertThat({ reading(tenant) { it.delete(RowId.of("n1")) } }, throws<Exception>())
        assertThat(reading(tenant) { table -> table.page().items.map { it.id.value to it.size } }, equalTo(listOf("n1" to 1)))
    }

    @Test
    fun `a write that throws changes nothing`() {
        val tenant = newTenant()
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
    fun `having names exactly the tenants with a matching row`() {
        val wanted = "topic-${System.nanoTime()}"
        val first = newTenant()
        val second = newTenant()
        val other = newTenant()
        writing(first) { it.insert(note("n1").copy(topic = wanted)) }
        writing(second) { table -> listOf("n1", "n2").forEach { table.insert(note(it).copy(topic = wanted)) } }
        writing(other) { it.insert(note("n1")) }

        assertThat(storage.read { it.having(notes, Note::topic eq wanted) }, equalTo(setOf(first, second)))
    }

    @Test
    fun `a page across tenants runs over every tenant's rows, oldest first`() {
        val run = System.nanoTime()
        val first = newTenant()
        val second = newTenant()
        val insert = { tenant: TenantId, id: String -> storage.write { it.tables(tenant)<RowId, Note>(listed).insert(note(id)) } }
        insert(first, "$run-a")
        insert(second, "$run-b")
        insert(first, "$run-c")

        val pages = generateSequence(storage.read { it.page(listed, Note::class, null, 2) }) { rows ->
            rows.next?.let { next -> storage.read { it.page(listed, Note::class, next, 2) } }
        }

        assertThat(pages.flatMap { it.items }.map { it.id.value }.filter { it.startsWith("$run-") }.toList(), equalTo(listOf("$run-a", "$run-b", "$run-c")))
    }

    @Test
    fun `concurrent writes to one row lose no update`() {
        val tenant = newTenant()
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
        val tenant = newTenant()
        writing(tenant) { it.insert(note("n1")) }

        writing(tenant) { table ->
            table.update(RowId.of("n2")) { it.copy(size = 2) }
            table.delete(RowId.of("n3"))
        }

        assertThat(reading(tenant) { table -> table.page().items.map { it.id.value to it.size } }, equalTo(listOf("n1" to 1)))
    }
}
