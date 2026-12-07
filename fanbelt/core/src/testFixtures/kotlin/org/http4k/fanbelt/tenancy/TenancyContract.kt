package org.http4k.fanbelt.tenancy

import com.natpryce.hamkrest.absent
import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.fanbelt.bus.Topic
import org.http4k.fanbelt.feature.Changes
import org.http4k.fanbelt.feature.Feature
import org.http4k.fanbelt.feature.Rejected
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.input.FieldName
import org.http4k.fanbelt.job.JobRow
import org.http4k.fanbelt.store.DocumentStorage
import org.http4k.fanbelt.store.Identified
import org.http4k.fanbelt.store.Note
import org.http4k.fanbelt.store.PagingJson
import org.http4k.fanbelt.store.RowId
import org.http4k.fanbelt.store.Rows
import org.http4k.fanbelt.store.Tables
import org.http4k.fanbelt.store.eq
import org.http4k.fanbelt.store.invoke
import org.http4k.fanbelt.store.notes
import org.http4k.fanbelt.store.oneOf
import org.http4k.fanbelt.store.theatres
import org.http4k.format.AutoMarshallingJson
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset.UTC

/**
 * How a tenancy creates, reads and deletes tenants, over any document storage.
 */
abstract class TenancyContract {
    abstract fun storage(runtime: AppRuntime, json: AutoMarshallingJson<*>): DocumentStorage

    data class Opening(val show: String, val city: String = "London")

    data class Theatre(override val id: TenantId, val city: String) : Identified<TenantId>

    protected object BoxOffice : Feature<Tables, String>({ it }) {
        val open by operation { tables, _, opening: Opening ->
            if (opening.show.isBlank()) return@operation Rejected(FieldName.of("show"), "A theatre opens with a show")
            tables<RowId, Note>(notes).insert(Note(RowId.of("first"), opening.show, null, 1))
            tables<TenantId, Theatre>(theatres).insert(Theatre(tables.tenant, opening.city))
            Changes.of(emptySet(), Unit)
        }

        val close by operation { _, actor, _: Unit ->
            if (actor != "owner") return@operation Rejected(FieldName.of("theatre"), "Only its owner closes a theatre")
            Changes.of(emptySet(), Unit)
        }

        val shows by state { tables -> tables<RowId, Note>(notes).page().map { it.topic } }
    }

    private val now = Instant.parse("2026-12-07T10:00:00Z")
    protected val infra = AppInfra(AppRuntime(clock = Clock.fixed(now, UTC), events = {})) { storage(it, PagingJson) }.apply { start() }
    private val run = System.nanoTime()
    protected val acme = TenantId.of("acme-$run")
    protected val globex = TenantId.of("globex-$run")

    @AfterEach
    fun stop() {
        infra.close()
        infra.runtime.close()
    }

    @Test
    fun `a tenant exists from the moment it's created`() {
        val tenancy = Tenancy(infra)

        assertThat(tenancy.create(acme), equalTo(Changes.of(emptySet(), Tenant(acme, now))))

        assertThat(tenancy.tenant(acme), equalTo(Tenant(acme, now)))
        assertThat(tenancy.tenant(globex), absent())
    }

    @Test
    fun `creating a tenant that exists is rejected`() {
        val tenancy = Tenancy(infra, create = BoxOffice.open)
        tenancy.create(acme, "ann", Opening("Midnight Owls"))

        assertThat(tenancy.create(acme, "ann", Opening("Hamlet")), equalTo(Rejected(FieldName.of("tenant"), "$acme already exists")))
        assertThat(infra.scope(acme).read(BoxOffice.shows), equalTo(listOf("Midnight Owls")))
    }

    @Test
    fun `the app's operation writes a new tenant's first facts, and a tenant it rejects is not created`() {
        val tenancy = Tenancy(infra, create = BoxOffice.open)

        assertThat(tenancy.create(acme, "ann", Opening("Midnight Owls")), equalTo(Changes.of(emptySet(), Tenant(acme, now))))
        assertThat(infra.scope(acme).read(BoxOffice.shows), equalTo(listOf("Midnight Owls")))

        assertThat(tenancy.create(globex, "ann", Opening("")), equalTo(Rejected(FieldName.of("show"), "A theatre opens with a show")))
        assertThat(tenancy.tenant(globex), absent())
    }

    @Test
    fun `tenants are read as a table across every tenant, a page at a time`() {
        val tenancy = Tenancy(infra)
        val initech = TenantId.of("initech-$run")
        listOf(acme, globex, initech).forEach { tenancy.create(it) }
        val these = Tenant::id oneOf setOf(acme, globex, initech)

        val first = tenancy.read { it.page(these, limit = 2) }
        assertThat(first.items, equalTo(listOf(Tenant(acme, now), Tenant(globex, now))))
        assertThat(tenancy.read { it.page(these, after = first.next, limit = 2) }, equalTo(Rows(listOf(Tenant(initech, now)), null)))
    }

    @Test
    fun `the app's tables keyed by tenant are read across every tenant, filtered and a page at a time`() {
        val tenancy = Tenancy(infra, create = BoxOffice.open)
        val initech = TenantId.of("initech-$run")
        tenancy.create(acme, "ann", Opening("Midnight Owls", "London"))
        tenancy.create(globex, "ann", Opening("Hamlet", "Paris"))
        tenancy.create(initech, "ann", Opening("Swan Lake", "London"))
        val inLondon = (Theatre::id oneOf setOf(acme, globex, initech)) and (Theatre::city eq "London")

        val first = tenancy.read(theatres, Theatre::class) { it.page(inLondon, limit = 1) }
        assertThat(first.items, equalTo(listOf(Theatre(acme, "London"))))
        assertThat(tenancy.read(theatres, Theatre::class) { it.page(inLondon, after = first.next, limit = 1) }, equalTo(Rows(listOf(Theatre(initech, "London")), null)))
    }

    @Test
    fun `deleting a tenant runs the app's operation, then removes it, and with it every row and recorded job it has`() {
        val tenancy = Tenancy(infra, create = BoxOffice.open, delete = BoxOffice.close)
        tenancy.create(acme, "ann", Opening("Midnight Owls"))
        tenancy.create(globex, "ann", Opening("Hamlet"))
        val job = Topic.of("@charge/$acme/42")
        infra.storage.write { it.globalTables().jobs().insert(JobRow(job)) }

        assertThat(tenancy.delete(acme, "owner"), equalTo(Changes.of(emptySet(), Unit)))

        assertThat(tenancy.tenant(acme), absent())
        assertThat(infra.storage.read { it.globalTables().jobs().page(JobRow::id eq job).items }, equalTo(emptyList()))
        assertThat(infra.scope(globex).read(BoxOffice.shows), equalTo(listOf("Hamlet")))

        tenancy.create(acme, "ann", Opening("Swan Lake"))
        assertThat(infra.scope(acme).read(BoxOffice.shows), equalTo(listOf("Swan Lake")))
    }

    @Test
    fun `a delete the app's operation rejects deletes nothing`() {
        val tenancy = Tenancy(infra, create = BoxOffice.open, delete = BoxOffice.close)
        tenancy.create(acme, "ann", Opening("Midnight Owls"))

        assertThat(tenancy.delete(acme, "ann"), equalTo(Rejected(FieldName.of("theatre"), "Only its owner closes a theatre")))

        assertThat(tenancy.tenant(acme), equalTo(Tenant(acme, now)))
        assertThat(infra.scope(acme).read(BoxOffice.shows), equalTo(listOf("Midnight Owls")))
    }

    @Test
    fun `deleting a tenant that doesn't exist is rejected`() {
        val tenancy = Tenancy(infra)

        assertThat(tenancy.delete(acme), equalTo(Rejected(FieldName.of("tenant"), "$acme doesn't exist")))
    }

    @Test
    fun `a tenancy with no delete operation always deletes`() {
        val tenancy = Tenancy(infra)
        tenancy.create(acme)

        assertThat(tenancy.delete(acme), equalTo(Changes.of(emptySet(), Unit)))
        assertThat(tenancy.tenant(acme), absent())
    }
}

private fun Tenancy<*, *>.tenant(id: TenantId) = read { it.page(Tenant::id eq id).items.firstOrNull() }
