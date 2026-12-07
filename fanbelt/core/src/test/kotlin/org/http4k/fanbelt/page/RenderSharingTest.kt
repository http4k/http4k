package org.http4k.fanbelt.page

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.containsSubstring
import com.natpryce.hamkrest.equalTo
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Uri
import org.http4k.events.Event
import org.http4k.fanbelt.RecordingSse
import org.http4k.fanbelt.bus.Topic
import org.http4k.fanbelt.companies
import org.http4k.fanbelt.connect
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.state.DerivedState
import org.http4k.fanbelt.state.reading
import org.http4k.fanbelt.store.Identified
import org.http4k.fanbelt.store.RowId
import org.http4k.fanbelt.store.TableName
import org.http4k.fanbelt.store.invoke
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.fanbelt.tenancy.Workspace
import org.http4k.fanbelt.testing.infrastructure.TestScheduler
import org.http4k.template.ViewModel
import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

class RenderSharingTest {
    private data class Shown(val value: String, val viewer: String) : ViewModel

    private data class Stored(override val id: RowId, val value: String) : Identified<RowId>

    private val scheduler = TestScheduler(Instant.parse("2026-01-01T00:00:00Z"))
    private val infra = AppInfra(AppRuntime(scheduler = scheduler)).apply { start() }
    private val topic = Topic.of("t")
    private val reads = AtomicInteger()
    private val values = TableName.of("values")
    private val workspace = Workspace(
        companies(infra, TenantId.of("acme"), TenantId.of("other")),
        template = "/",
        tenant = { TenantId.of(it.query("tenant") ?: "acme") },
        root = { Uri.of("/?tenant=$it") },
    )
    private val shown = DerivedState<String, String>("shown") { ctx, _ ->
        ctx.watch(topic)
        reads.incrementAndGet()
        ctx.tracker.tables.invoke<RowId, Stored>(values).get(RowId.of("v"))!!.value
    }

    init {
        listOf("acme", "other").forEach { tenant -> infra.storage.write { it.tenantTables(TenantId.of(tenant)).invoke<RowId, Stored>(values).insert(Stored(RowId.of("v"), "v1")) } }
    }
    private val region = Region(
        "r", { """<p id="r">$it</p>""" },
        key = { _: Request -> "shared" },
        state = shown,
        view = { model, viewer: String, _ -> Shown(model, viewer) },
    )
    private val viewing = Viewing({ request -> request.query("viewer").orEmpty() })
    private val page = Page(workspace, Layout(listOf(region), { it.toString() }) { _, _ -> Shown("", "") }, viewing)

    private fun connect(viewer: Int, tenant: String = "acme", page: Page = this.page): RecordingSse {
        val stream = page.connect(Request(GET, "/?viewer=$viewer&tenant=$tenant"))
        scheduler.runUntilIdle()
        return stream
    }

    private fun change(to: String, tenant: String = "acme") {
        infra.storage.write { it.tenantTables(TenantId.of(tenant)).invoke<RowId, Stored>(values).update(RowId.of("v")) { stored -> stored.copy(value = to) } }
        workspace.scope(Request(GET, "/?tenant=$tenant")).bus.publish(topic)
        scheduler.runUntilIdle()
    }

    @Test
    fun `one change reads a shared model once, and every connection gets its own view`() {
        val connections = (1..100).map(::connect)
        reads.set(0)

        change("v2")

        assertThat(reads.get(), equalTo(1))
        connections.forEachIndexed { i, received ->
            assertThat(received.received.size, equalTo(2))
            assertThat(received.received.last(), containsSubstring("Shown(value=v2, viewer=${i + 1})"))
        }
    }

    @Test
    fun `a view that ignores the viewer is rendered once per change, however many are watching`() {
        val renders = AtomicInteger()
        val everyone = Region("everyone", { renders.incrementAndGet(); """<p id="everyone">$it</p>""" }, key = { _: Request -> "shared" }, state = shown) { model: String, _ ->
            Shown(model, "everyone")
        }
        val page = Page(workspace, Layout(listOf(everyone), { it.toString() }) { _, _ -> Shown("", "") }, viewing)
        val connections = (1..100).map { connect(it, page = page) }
        renders.set(0)

        change("v2")

        assertThat(renders.get(), equalTo(1))
        connections.forEach { assertThat(it.received.last(), containsSubstring("Shown(value=v2, viewer=everyone)")) }
    }

    @Test
    fun `an unchanged model reads once and sends nothing`() {
        val connections = (1..100).map(::connect)
        reads.set(0)

        change("v1")

        assertThat(reads.get(), equalTo(1))
        connections.forEach { assertThat(it.received.size, equalTo(1)) }
    }

    @Test
    fun `the same key in two tenants never shares a model or a change`() {
        val acme = connect(1, "acme")
        val other = connect(2, "other")

        change("v2", "other")

        assertThat(acme.received.size, equalTo(1))
        assertThat(other.received.size, equalTo(2))
        assertThat(other.received.last(), containsSubstring("Shown(value=v2, viewer=2)"))
    }

    @Test
    fun `every template a region switches to must carry the region's id, not just the first`() {
        val switching = Region(
            "switching",
            { if ((it as Shown).value == "gone") "<p>gone</p>" else """<p id="switching">here</p>""" },
            { _: Request -> "shared" },
            shown,
        ) { model, show: String?, _ -> Shown(show ?: model, "") }
        val reported = CopyOnWriteArrayList<Event>()
        fun paint(request: Request) = workspace.scope(request).reading { ctx -> switching.firstPaint(ctx, request, request.query("show")) { reported += it } }.value.html()

        paint(Request(GET, "/"))
        val gone = paint(Request(GET, "/?show=gone"))

        assertThat(gone, equalTo("""<div id="switching"></div>"""))
        assertThat(reported.filterIsInstance<RedrawFailed>().map { it.cause.message }, equalTo(listOf("region switching must render one root element with id=\"switching\"")))
    }
}
