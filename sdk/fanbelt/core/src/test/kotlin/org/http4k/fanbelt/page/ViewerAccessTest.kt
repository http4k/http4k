package org.http4k.fanbelt.page

import com.natpryce.hamkrest.anyElement
import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.containsSubstring
import com.natpryce.hamkrest.equalTo
import com.natpryce.hamkrest.isEmpty
import com.natpryce.hamkrest.throws
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Status.Companion.FORBIDDEN
import org.http4k.core.Status.Companion.NOT_FOUND
import org.http4k.core.Status.Companion.OK
import org.http4k.core.Uri
import org.http4k.events.Event
import org.http4k.events.MetadataEvent
import org.http4k.fanbelt.RecordingSse
import org.http4k.fanbelt.acmeWorkspace
import org.http4k.fanbelt.bus.Subscription
import org.http4k.fanbelt.bus.Topic
import org.http4k.fanbelt.connect
import org.http4k.fanbelt.feature.Access
import org.http4k.fanbelt.feature.ActorKey
import org.http4k.fanbelt.feature.Allowed
import org.http4k.fanbelt.feature.Denied
import org.http4k.fanbelt.feature.Hidden
import org.http4k.fanbelt.feature.Rejected
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.input.FieldName
import org.http4k.fanbelt.state.DerivedState
import org.http4k.fanbelt.state.StateName
import org.http4k.fanbelt.testing.infrastructure.TestScheduler
import org.http4k.lens.Query
import org.http4k.template.ViewModel
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

class ViewerAccessTest {
    private data class Shown(val text: String) : ViewModel

    private val scheduler = TestScheduler(Instant.parse("2026-01-01T00:00:00Z"))
    private val events = mutableListOf<Event>()
    private val infra = AppInfra(AppRuntime(scheduler = scheduler, events = { events += it })).apply { start() }
    private val workspace = acmeWorkspace(infra)
    private val staff = Topic.of("staff")
    private val access = ConcurrentHashMap(
        mapOf(
            "sam" to Allowed("sam"),
            "eve" to Denied,
            "ghost" to Hidden,
            "rex" to Rejected(FieldName.of("badge"), "Expired")
        )
    )

    private val member = DerivedState<ActorKey<String, Unit>, Access<String>>("member") { ctx, (viewer, _) ->
        ctx.watch(staff)
        access.getValue(viewer)
    }
    private val board = DerivedState<Unit, String>("board") { _, _ -> "the board" }
    private val region = Region("board", { """<p id="board">${(it as Shown).text}</p>""" }, board) { text -> Shown(text) }
    private val actor = { request: Request -> request.query("as")!! }
    private val room = Query.required("room")
    private val badge = DerivedState<ActorKey<String, String>, Access<String>>("badge") { _, (viewer, room) -> Allowed("badge of $viewer for $room") }
    private val layout = Layout(listOf(region), { (it as Shown).text }) { shell -> Shown(shell.regions.values.joinToString("")) }
    private val page = Page(workspace, layout, Viewing(actor, member))
    private val toLobby = Page(workspace, layout, Viewing(actor, member, { Uri.of("/lobby") }))

    private fun revoke(from: Page): RecordingSse {
        val stream = from.connect(Request(GET, "/?as=sam"))
        scheduler.runUntilIdle()
        access["sam"] = Denied
        workspace.scope(Request(GET, "/")).bus.publish(staff)
        scheduler.runUntilIdle()
        return stream
    }

    @Test
    fun `a stream whose first write fails stops checking its viewer's rule`() {
        val checks = AtomicInteger()
        val counted = DerivedState<ActorKey<String, Unit>, Access<String>>("counted") { ctx, (viewer, _) ->
            ctx.watch(staff)
            checks.incrementAndGet()
            access.getValue(viewer)
        }
        val guarded = Page(workspace, layout, Viewing(actor, counted))

        val request = Request(GET, "/?as=sam")
        val stream = RecordingSse(request, refusing = true)

        assertThat({ guarded.sse(request).consumer(stream) }, throws<java.io.IOException>())
        scheduler.runUntilIdle()
        val checksAfterFailing = checks.get()

        workspace.scope(Request(GET, "/")).bus.publish(staff)
        scheduler.runUntilIdle()

        assertThat(stream.closed, equalTo(true))
        assertThat(checks.get(), equalTo(checksAfterFailing))
    }

    @Test
    fun `a stream whose connect fails stops checking its viewer's rule`() {
        val checks = AtomicInteger()
        val counted = DerivedState<ActorKey<String, Unit>, Access<String>>("counted") { ctx, (viewer, _) ->
            ctx.watch(staff)
            checks.incrementAndGet()
            access.getValue(viewer)
        }
        val failing = Page(workspace, layout, Viewing(actor, counted) { _, _ -> error("presence is down") })

        assertThat({ failing.connect(Request(GET, "/?as=sam")) }, throws<IllegalStateException>())
        val checksAfterFailing = checks.get()

        workspace.scope(Request(GET, "/")).bus.publish(staff)
        scheduler.runUntilIdle()

        assertThat(checks.get(), equalTo(checksAfterFailing))
    }

    @Test
    fun `a stream the engine never opens doesn't check its viewer's rule`() {
        val checks = AtomicInteger()
        val counted = DerivedState<ActorKey<String, Unit>, Access<String>>("counted") { ctx, (viewer, _) ->
            ctx.watch(staff)
            checks.incrementAndGet()
            access.getValue(viewer)
        }
        val guarded = Page(workspace, layout, Viewing(actor, counted))

        guarded.sse(Request(GET, "/?as=sam"))
        scheduler.runUntilIdle()
        val checksBeforeOpening = checks.get()

        workspace.scope(Request(GET, "/")).bus.publish(staff)
        scheduler.runUntilIdle()

        assertThat(checks.get(), equalTo(checksBeforeOpening))
    }

    @Test
    fun `a stream whose rule can't be read is refused and leaves nothing checking it`() {
        val checks = AtomicInteger()
        val down = AtomicBoolean(true)
        val counted = DerivedState<ActorKey<String, Unit>, Access<String>>("counted") { ctx, (viewer, _) ->
            ctx.watch(staff)
            checks.incrementAndGet()
            check(!down.getAndSet(false)) { "database is down" }
            access.getValue(viewer)
        }
        val guarded = Page(workspace, layout, Viewing(actor, counted))

        assertThat({ guarded.sse(Request(GET, "/?as=sam")) }, throws<IllegalStateException>())
        val checksAfterFailing = checks.get()

        scheduler.tick(Duration.ofSeconds(5))
        workspace.scope(Request(GET, "/")).bus.publish(staff)
        scheduler.runUntilIdle()

        assertThat(checks.get(), equalTo(checksAfterFailing))
    }

    @Test
    fun `a page whose rule has no key is given just the actor`() {
        val byActor = Page(workspace, layout, Viewing(actor, member))

        assertThat(byActor.http(Request(GET, "/?as=sam")).status, equalTo(OK))
        assertThat(byActor.http(Request(GET, "/?as=eve")).status, equalTo(FORBIDDEN))
    }

    @Test
    fun `a page's connect is handed who is viewing, the page's key and what its rule found`() {
        val connected = mutableListOf<Admitted<String, String, String>>()
        val byBadge = Page(workspace, layout, Viewing(actor, room, badge) { _, admitted -> connected += admitted; Subscription {} })

        byBadge.connect(Request(GET, "/?as=sam&room=lobby"))
        scheduler.runUntilIdle()

        assertThat(connected, equalTo(listOf(Admitted("sam", "lobby", "badge of sam for lobby"))))
    }

    @Test
    fun `a page with no rule is handed the actor and its key as it connects`() {
        val connected = mutableListOf<String>()
        val open = Page(workspace, layout, Viewing(actor, room) { _, (who, where) -> connected += "$who in $where"; Subscription {} })

        open.connect(Request(GET, "/?as=sam&room=lobby"))
        scheduler.runUntilIdle()

        assertThat(connected, equalTo(listOf("sam in lobby")))
    }

    @Test
    fun `a page's template is handed who is viewing, the page's key and what its rule found`() {
        val page = Page(workspace, Layout(listOf(region), { (it as Shown).text }) { _, (who, where, found) -> Shown("$who, $where: $found") }, Viewing(actor, room, badge))

        assertThat(page.http(Request(GET, "/?as=sam&room=lobby")).bodyString(), equalTo("sam, lobby: badge of sam for lobby"))
    }

    @Test
    fun `a page whose rule is on the actor alone is still handed its key`() {
        val page = Page(workspace, Layout(listOf(region), { (it as Shown).text }) { _, (who, where, found) -> Shown("$who, $where: $found") }, Viewing(actor, room, member))

        assertThat(page.http(Request(GET, "/?as=sam&room=lobby")).bodyString(), equalTo("sam, lobby: sam"))
    }

    @Test
    fun `a page with no rule draws its template with the actor`() {
        val page = Page(workspace, Layout(listOf(region), { (it as Shown).text }) { _, (who) -> Shown(who) }, Viewing(actor))

        assertThat(page.http(Request(GET, "/?as=sam")).bodyString(), equalTo("sam"))
    }

    @Test
    fun `a page shows to a viewer its rule allows, and answers 403 to one it denies and 404 to one it hides`() {
        assertThat(page.http(Request(GET, "/?as=sam")).status, equalTo(OK))
        assertThat(page.http(Request(GET, "/?as=eve")).status, equalTo(FORBIDDEN))
        assertThat(page.http(Request(GET, "/?as=ghost")).status, equalTo(NOT_FOUND))
    }

    @Test
    fun `a rule that rejects a viewer is a 403 to a page, as a denial is`() {
        assertThat(page.http(Request(GET, "/?as=rex")).status, equalTo(FORBIDDEN))
        assertThat(page.sse(Request(GET, "/?as=rex")).status, equalTo(FORBIDDEN))
    }

    @Test
    fun `a refused viewer is sent home, and sees none of the page`() {
        val refused = page.http(Request(GET, "/?as=eve")).bodyString()

        assertThat(refused, containsSubstring("""window.location.assign("/")"""))
        assertThat(refused, !containsSubstring("the board"))
    }

    @Test
    fun `a viewer the rule refuses is refused a stream`() {
        assertThat(page.sse(Request(GET, "/?as=eve")).status, equalTo(FORBIDDEN))
        assertThat(page.sse(Request(GET, "/?as=ghost")).status, equalTo(NOT_FOUND))
    }

    @Test
    fun `a page reports who its rule refused, whether arriving or streaming`() {
        page.http(Request(GET, "/?as=eve"))
        page.sse(Request(GET, "/?as=ghost"))
        page.http(Request(GET, "/?as=sam"))

        assertThat(
            events.filterIsInstance<MetadataEvent>().map { it.event }.filterIsInstance<PageRefused>(),
            equalTo(listOf(PageRefused(StateName.of("member"), "eve", null, Denied), PageRefused(StateName.of("member"), "ghost", null, Hidden)))
        )
    }

    @Test
    fun `an open page sends its viewer home when the rule stops allowing them`() {
        assertThat(revoke(page).received, anyElement(containsSubstring("""window.location.assign("/")""")))
    }

    @Test
    fun `a page can send a refused viewer somewhere else, whether arriving or watching`() {
        assertThat(toLobby.http(Request(GET, "/?as=eve")).bodyString(), containsSubstring("""window.location.assign("/lobby")"""))
        assertThat(revoke(toLobby).received, anyElement(containsSubstring("""window.location.assign("/lobby")""")))
    }

    @Test
    fun `a refused viewer's stream ends once they are sent away`() {
        assertThat(revoke(page).closed, equalTo(true))
    }

    @Test
    fun `an open page the rule still allows is not sent away`() {
        val stream = page.connect(Request(GET, "/?as=sam"))
        scheduler.runUntilIdle()

        workspace.scope(Request(GET, "/")).bus.publish(staff)
        scheduler.runUntilIdle()

        assertThat(stream.received.filter { it.contains("window.location.assign") }, isEmpty)
        assertThat(stream.closed, equalTo(false))
    }
}
