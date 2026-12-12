package org.http4k.fanbelt.infrastructure

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import io.opentelemetry.api.trace.SpanKind.CLIENT
import org.http4k.core.ContentType.Companion.APPLICATION_JSON
import org.http4k.core.Filter
import org.http4k.core.HttpHandler
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.OK
import org.http4k.core.Uri
import org.http4k.core.then
import org.http4k.events.Event
import org.http4k.events.HttpEvent
import org.http4k.events.MetadataEvent
import org.http4k.events.ProtocolEvent
import org.http4k.fanbelt.Tracing
import org.http4k.filter.ZipkinTraces
import org.http4k.testing.Approver
import org.http4k.testing.JsonApprovalTest
import org.http4k.testing.assertApproved
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset.UTC

@ExtendWith(JsonApprovalTest::class)
class AppRuntimeTest {
    private val echoesTrace: HttpHandler = { Response(OK).body(it.header("trace").orEmpty()) }

    @Test
    fun `events carry the current trace, and each outbound call is traced in it`() {
        val tracing = Tracing()
        val recorded = mutableListOf<Event>()
        val runtime = AppRuntime(http = { Response(OK) }, events = { recorded += it }, openTelemetry = tracing.openTelemetry)

        val request = tracing.inRequest {
            runtime.events(Thing)
            runtime.http(Request(GET, "/"))
        }

        val trace = request.spanContext.traceId
        assertThat(recorded.map { ((it as MetadataEvent).metadata["traces"] as ZipkinTraces).traceId.value }, equalTo(listOf(trace, trace)))
        assertThat(tracing.finished.filter { it.kind == CLIENT }.map { it.traceId }, equalTo(listOf(trace)))
    }

    @Test
    fun `by default, events go to stdout as JSON and onto the current span`(approver: Approver) {
        val tracing = Tracing()
        val stdout = ByteArrayOutputStream()
        val original = System.out
        System.setOut(PrintStream(stdout, true))
        try {
            val runtime = AppRuntime(clock = Clock.fixed(Instant.EPOCH, UTC), openTelemetry = tracing.openTelemetry)
            tracing.inRequest { runtime.events(Noted("hello")) }
        } finally {
            System.setOut(original)
        }

        assertThat(tracing.finished.single().events.map { it.name }, equalTo(listOf("Noted")))
        approver.assertApproved(stdout.toString(), APPLICATION_JSON)
    }

    @Test
    fun `each outbound call is reported to the runtime's events`() {
        val recorded = mutableListOf<Event>()
        val runtime = AppRuntime(clock = Clock.fixed(Instant.EPOCH, UTC), http = { Response(OK) }, events = { recorded += it })

        runtime.http(Request(GET, "http://example.com/orders"))

        assertThat(
            recorded.map { (it as MetadataEvent).event },
            equalTo(listOf<Event>(HttpEvent.Outgoing(Uri.of("http://example.com/orders"), GET, OK, 0, "orders")))
        )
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
        assertThat(recorded.map { (it as MetadataEvent).event::class }, equalTo(listOf(ProtocolEvent.Outgoing::class, Thing::class)))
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

data class Noted(val note: String) : Event
