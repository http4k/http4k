package org.http4k.fanbelt.tenancy

import com.natpryce.hamkrest.absent
import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.fanbelt.bus.Topic
import org.http4k.fanbelt.feature.Allowed
import org.http4k.fanbelt.feature.Changes
import org.http4k.fanbelt.feature.Denied
import org.http4k.fanbelt.feature.Feature
import org.http4k.fanbelt.feature.Rejected
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.input.FieldName
import org.http4k.fanbelt.job.JobRow
import org.http4k.fanbelt.job.Jobs
import org.http4k.fanbelt.job.jobs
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
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit.SECONDS

/**
 * How a tenancy creates, reads and deletes tenants, over any document storage.
 */
abstract class TenancyContract {
    abstract fun storage(runtime: AppRuntime, json: AutoMarshallingJson<*>): DocumentStorage

    data class Opening(val show: String, val city: String = "London")

    data class Theatre(override val id: TenantId, val city: String) : Identified<TenantId>

    protected class BoxOffice : Feature<Tables, String>({ it }) {
        val welcomed = CopyOnWriteArrayList<TenantId>()
        val welcoming = CountDownLatch(1)

        val staff by rule { _, actor -> if (actor == "ann") Allowed(actor) else Denied }

        val shows by state { tables -> tables<RowId, Note>(notes).page().map { it.topic } }

        val welcome by job(RowId) { scope, _ ->
            welcomed += scope.tenant
            welcoming.countDown()
        }
    }

    protected class Theatres(boxOffice: BoxOffice) : Tenancy<Tables, String>(boxOffice) {
        val open by creating { tables, _, opening: Opening -> opening(tables, opening) }

        val openByStaff by creating(boxOffice.staff) { tables, _, opening: Opening, _ -> opening(tables, opening) }

        val openWelcoming by creating { tables, _, opening: Opening ->
            opening(tables, opening)
            Changes.of(boxOffice.welcome.topic(RowId.of("first")))
        }

        val close by deleting { _, actor -> if (actor == "owner") Allowed(Unit) else Rejected(FieldName.of("theatre"), "Only its owner closes a theatre") }

        private fun opening(tables: Tables, opening: Opening) = when {
            opening.show.isBlank() -> Rejected(FieldName.of("show"), "A theatre opens with a show")

            else -> {
                tables<RowId, Note>(notes).insert(Note(RowId.of("first"), opening.show, null, 1))
                tables<TenantId, Theatre>(theatres).insert(Theatre(tables.tenant, opening.city))
                Changes.none()
            }
        }
    }

    private val now = Instant.parse("2026-12-07T10:00:00Z")
    protected val infra = AppInfra(AppRuntime(clock = Clock.fixed(now, UTC), events = {})) { storage(it, PagingJson) }.apply { start() }
    protected val workspace = Workspace(infra, "/{theatre}")
    protected val boxOffice = BoxOffice()
    protected val tenancy = Theatres(boxOffice)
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
        assertThat(PlainTenancy.create(infra, acme), equalTo(Changes.of(emptySet(), Tenant(acme, now))))

        assertThat(workspace.tenant(acme), equalTo(Tenant(acme, now)))
        assertThat(workspace.tenant(globex), absent())
    }

    @Test
    fun `creating a tenant that exists is rejected`() {
        tenancy.open(infra, acme, "ann", Opening("Midnight Owls"))

        assertThat(tenancy.open(infra, acme, "ann", Opening("Hamlet")), equalTo(Rejected(FieldName.of("tenant"), "$acme already exists")))
        assertThat(infra.scope(acme).read(boxOffice.shows), equalTo(listOf("Midnight Owls")))
    }

    @Test
    fun `a creation writes a new tenant's first facts, and a tenant it rejects is not created`() {
        assertThat(tenancy.open(infra, acme, "ann", Opening("Midnight Owls")), equalTo(Changes.of(emptySet(), Tenant(acme, now))))
        assertThat(infra.scope(acme).read(boxOffice.shows), equalTo(listOf("Midnight Owls")))

        assertThat(tenancy.open(infra, globex, "ann", Opening("")), equalTo(Rejected(FieldName.of("show"), "A theatre opens with a show")))
        assertThat(workspace.tenant(globex), absent())
    }

    @Test
    fun `a creation guarded by a rule creates nothing for an actor the rule refuses`() {
        assertThat(tenancy.openByStaff(infra, acme, "bob", Opening("Midnight Owls")), equalTo(Denied))
        assertThat(workspace.tenant(acme), absent())

        assertThat(tenancy.openByStaff(infra, acme, "ann", Opening("Midnight Owls")), equalTo(Changes.of(emptySet(), Tenant(acme, now))))
    }

    @Test
    fun `a creation can name a job, which runs in the new tenant`() {
        Jobs(infra, boxOffice.welcome).apply { start() }.use {
            tenancy.openWelcoming(infra, acme, "ann", Opening("Midnight Owls"))

            assertThat(boxOffice.welcoming.await(5, SECONDS), equalTo(true))
            assertThat(boxOffice.welcomed.toList(), equalTo(listOf(acme)))
        }
    }

    @Test
    fun `tenants are read across every tenant, a page at a time`() {
        val initech = TenantId.of("initech-$run")
        listOf(acme, globex, initech).forEach { PlainTenancy.create(infra, it) }
        val these = Tenant::id oneOf setOf(acme, globex, initech)

        val first = workspace.directory { it.page(these, limit = 2) }
        assertThat(first.items, equalTo(listOf(Tenant(acme, now), Tenant(globex, now))))
        assertThat(workspace.directory { it.page(these, after = first.next, limit = 2) }, equalTo(Rows(listOf(Tenant(initech, now)), null)))
    }

    @Test
    fun `the app's tables keyed by tenant are read across every tenant, filtered and a page at a time`() {
        val initech = TenantId.of("initech-$run")
        tenancy.open(infra, acme, "ann", Opening("Midnight Owls", "London"))
        tenancy.open(infra, globex, "ann", Opening("Hamlet", "Paris"))
        tenancy.open(infra, initech, "ann", Opening("Swan Lake", "London"))
        val inLondon = (Theatre::id oneOf setOf(acme, globex, initech)) and (Theatre::city eq "London")

        val first = workspace.directory(theatres, Theatre::class) { it.page(inLondon, limit = 1) }
        assertThat(first.items, equalTo(listOf(Theatre(acme, "London"))))
        assertThat(workspace.directory(theatres, Theatre::class) { it.page(inLondon, after = first.next, limit = 1) }, equalTo(Rows(listOf(Theatre(initech, "London")), null)))
    }

    @Test
    fun `a deletion runs in the tenant, then removes it, and with it every row and recorded job it has`() {
        tenancy.open(infra, acme, "ann", Opening("Midnight Owls"))
        tenancy.open(infra, globex, "ann", Opening("Hamlet"))
        val job = Topic.of("@charge/$acme/42")
        infra.storage.write { it.globalTables().jobs().insert(JobRow(job)) }

        assertThat(tenancy.close(infra, acme, "owner"), equalTo(Changes.of(emptySet(), Unit)))

        assertThat(workspace.tenant(acme), absent())
        assertThat(infra.storage.read { it.globalTables().jobs().page(JobRow::id eq job).items }, equalTo(emptyList()))
        assertThat(infra.scope(globex).read(boxOffice.shows), equalTo(listOf("Hamlet")))

        tenancy.open(infra, acme, "ann", Opening("Swan Lake"))
        assertThat(infra.scope(acme).read(boxOffice.shows), equalTo(listOf("Swan Lake")))
    }

    @Test
    fun `a deletion that refuses deletes nothing`() {
        tenancy.open(infra, acme, "ann", Opening("Midnight Owls"))

        assertThat(tenancy.close(infra, acme, "ann"), equalTo(Rejected(FieldName.of("theatre"), "Only its owner closes a theatre")))

        assertThat(workspace.tenant(acme), equalTo(Tenant(acme, now)))
        assertThat(infra.scope(acme).read(boxOffice.shows), equalTo(listOf("Midnight Owls")))
    }

    @Test
    fun `deleting a tenant that doesn't exist is rejected`() {
        assertThat(tenancy.close(infra, acme, "owner"), equalTo(Rejected(FieldName.of("tenant"), "$acme doesn't exist")))
    }

    @Test
    fun `a plain tenancy creates and deletes whenever asked`() {
        PlainTenancy.create(infra, acme)

        assertThat(PlainTenancy.delete(infra, acme), equalTo(Changes.of(emptySet(), Unit)))
        assertThat(workspace.tenant(acme), absent())
    }
}

private fun Workspace.tenant(id: TenantId) = directory { it.page(Tenant::id eq id).items.firstOrNull() }
