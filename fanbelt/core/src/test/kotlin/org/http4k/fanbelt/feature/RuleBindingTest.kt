package org.http4k.fanbelt.feature

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.BAD_REQUEST
import org.http4k.core.Status.Companion.FORBIDDEN
import org.http4k.core.Status.Companion.NOT_FOUND
import org.http4k.core.Status.Companion.OK
import org.http4k.events.Event
import org.http4k.events.MetadataEvent
import org.http4k.fanbelt.acmeWorkspace
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.state.StateName
import org.http4k.fanbelt.tenancy.read
import org.http4k.fanbelt.testing.infrastructure.TestScheduler
import org.http4k.lens.Path
import org.http4k.lens.Query
import org.http4k.lens.int
import org.http4k.routing.bind
import org.http4k.routing.routes
import org.junit.jupiter.api.Test
import java.time.Instant

class RuleBindingTest {
    private object Notes : Feature<Unit, String>({}) {
        private val notes = mapOf(1 to "Buy milk", 2 to "Sam's secret")

        val yourNote by rule { _, reader, id: Int ->
            when {
                id !in notes -> Hidden
                id == 2 && reader != "sam" -> Denied
                else -> Allowed(notes.getValue(id))
            }
        }

        val pinboard by rule { _, reader -> if (reader == "sam") Allowed(notes.values.joinToString()) else Denied }
    }

    private val events = mutableListOf<Event>()
    private val infra = AppInfra(AppRuntime(scheduler = TestScheduler(), events = { events += it })).apply { start() }
    private val workspace = acmeWorkspace(infra)
    private val id = Path.int().of("id")
    private val reader = Query.required("as")

    private val app = routes(
        "/notes/{id}" bind GET to workspace.read(Notes.yourNote, reader, id) { note, id -> Response(OK).body("$id: $note") },
        "/pinboard" bind GET to workspace.read(Notes.pinboard, reader) { pinned -> Response(OK).body(pinned) },
        "/notes/{id}/for" bind GET to workspace.read(Notes.yourNote, reader, id) { note, reader, id -> Response(OK).body("$id for $reader: $note") },
        "/pinboard/for" bind GET to workspace.read(Notes.pinboard, reader) { pinned, reader -> Response(OK).body("$reader sees $pinned") },
    )

    @Test
    fun `a route bound to a rule answers with what the rule found`() {
        val response = app(Request(GET, "/notes/2?as=sam"))

        assertThat(response.status, equalTo(OK))
        assertThat(response.bodyString(), equalTo("2: Sam's secret"))
    }

    @Test
    fun `a route bound to a rule answers a refusal with its status`() {
        assertThat(app(Request(GET, "/notes/2?as=eve")).status, equalTo(FORBIDDEN))
        assertThat(app(Request(GET, "/notes/9?as=sam")).status, equalTo(NOT_FOUND))
    }

    @Test
    fun `a route bound to a rule reports who it refused, and what about`() {
        app(Request(GET, "/notes/2?as=eve"))
        app(Request(GET, "/notes/9?as=sam"))
        app(Request(GET, "/pinboard?as=eve"))
        app(Request(GET, "/notes/1?as=eve"))

        assertThat(
            events.filterIsInstance<MetadataEvent>().map { it.event }.filterIsInstance<ReadRefused>(),
            equalTo(
                listOf(
                    ReadRefused(StateName.of("yourNote"), "eve", 2, Denied),
                    ReadRefused(StateName.of("yourNote"), "sam", 9, Hidden),
                    ReadRefused(StateName.of("pinboard"), "eve", null, Denied),
                )
            )
        )
    }

    @Test
    fun `a key that doesn't parse is a bad request, as it is for a page or an operation`() {
        assertThat(app(Request(GET, "/notes/two?as=sam")).status, equalTo(BAD_REQUEST))
        assertThat(app(Request(GET, "/notes/1")).status, equalTo(BAD_REQUEST))
    }

    @Test
    fun `a rule with no key binds with the actor alone`() {
        assertThat(app(Request(GET, "/pinboard?as=sam")).bodyString(), equalTo("Buy milk, Sam's secret"))
        assertThat(app(Request(GET, "/pinboard?as=eve")).status, equalTo(FORBIDDEN))
    }

    @Test
    fun `a route's handler can be handed the actor, as a region's view is`() {
        assertThat(app(Request(GET, "/notes/2/for?as=sam")).bodyString(), equalTo("2 for sam: Sam's secret"))
        assertThat(app(Request(GET, "/pinboard/for?as=sam")).bodyString(), equalTo("sam sees Buy milk, Sam's secret"))
    }
}
