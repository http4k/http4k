package org.http4k.fanbelt.infrastructure

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.core.Filter
import org.http4k.core.HttpHandler
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.OK
import org.http4k.core.then
import org.http4k.events.Event
import org.junit.jupiter.api.Test
import java.time.Duration

class AppRuntimeTest {
    private val echoesTrace: HttpHandler = { Response(OK).body(it.header("trace").orEmpty()) }

    @Test
    fun `filtering events keeps the outbound http client`() {
        val runtime = AppRuntime(http = echoesTrace).withEvents {}

        assertThat(runtime.http(Request(GET, "/")).status, equalTo(OK))
    }

    @Test
    fun `an outbound http client wraps the runtime's own, and keeps its clock, events and scheduler`() {
        val recorded = mutableListOf<Event>()
        val runtime = AppRuntime(http = echoesTrace, events = { recorded += it })
        val traced = runtime.withHttp(Filter { next -> { next(it.header("trace", "abc")) } }.then(runtime.http))

        assertThat(traced.http(Request(GET, "/")).bodyString(), equalTo("abc"))
        assertThat(traced.clock, equalTo(runtime.clock))
        assertThat(traced.scheduler, equalTo(runtime.scheduler))
        traced.events(Thing)
        assertThat(recorded.size, equalTo(1))
    }

    @Test
    fun `decorations made one after another all hold`() {
        val recorded = mutableListOf<Event>()
        val runtime = AppRuntime(http = echoesTrace, events = { recorded += it })
            .withEvents { recorded += Marked }
            .withHttp(Filter { next -> { next(it.header("trace", "abc")) } }.then(echoesTrace))
            .withEvents { recorded += Remarked }

        runtime.events(Thing)

        assertThat(runtime.http(Request(GET, "/")).bodyString(), equalTo("abc"))
        assertThat(recorded.toList(), equalTo(listOf<Event>(Remarked)))
    }

    @Test
    fun `closing the runtime doesn't wait for work scheduled for later, such as a read when a reservation lapses`() {
        val runtime = AppRuntime()
        runtime.scheduler.schedule(Duration.ofHours(1)) {}

        val closing = Thread { runtime.close() }.apply { start() }
        closing.join(5000)

        assertThat(closing.isAlive, equalTo(false))
    }
}

private object Thing : Event

private object Marked : Event

private object Remarked : Event
