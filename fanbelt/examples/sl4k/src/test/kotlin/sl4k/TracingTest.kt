package sl4k

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import io.opentelemetry.api.trace.SpanKind
import io.opentelemetry.api.trace.propagation.W3CTraceContextPropagator
import io.opentelemetry.context.propagation.ContextPropagators
import io.opentelemetry.sdk.OpenTelemetrySdk
import io.opentelemetry.sdk.testing.exporter.InMemorySpanExporter
import io.opentelemetry.sdk.trace.SdkTracerProvider
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor
import org.http4k.core.Request
import org.http4k.events.Event
import org.http4k.events.MetadataEvent
import org.http4k.fanbelt.events.Executed
import org.http4k.fanbelt.feature.OperationName
import org.http4k.filter.ZipkinTraces
import org.junit.jupiter.api.Test
import sl4k.web.viewerCookie

class TracingTest {
    private val spans = InMemorySpanExporter.create()
    private val openTelemetry = OpenTelemetrySdk.builder()
        .setTracerProvider(SdkTracerProvider.builder().addSpanProcessor(SimpleSpanProcessor.create(spans)).build())
        .setPropagators(ContextPropagators.create(W3CTraceContextPropagator.getInstance()))
        .build()
    private val cookie = viewerCookie(viewerNamed("ann"))

    @Test
    fun `a request is traced, and the operation it runs reports in its trace`() {
        val app = ChatApp(openTelemetry = openTelemetry)

        app.post("c/general/messages", cookie, """{"text":"Hi"}""")

        val request = spans.finishedSpanItems.single { it.kind == SpanKind.SERVER }
        val posted = app.events.tracesOf<Executed> { it.operation == OperationName.of("post") }
        assertThat(posted, equalTo(listOf(request.traceId)))
    }

    @Test
    fun `fetching a link's preview is traced, and the site is told the trace`() {
        val asked = mutableListOf<Request>()
        val app = ChatApp(sites = { asked += it; fakeSites(it) }, openTelemetry = openTelemetry)

        app.post("c/general/messages", cookie, """{"text":"https://example.test/article"}""")
        app.scheduler.runUntilIdle()

        val fetch = spans.finishedSpanItems.single { it.kind == SpanKind.CLIENT }
        assertThat(asked.map { it.header("traceparent")?.split("-")?.get(1) }, equalTo(listOf<String?>(fetch.traceId)))
    }
}

private inline fun <reified E : Event> List<Event>.tracesOf(crossinline matching: (E) -> Boolean) = mapNotNull { event ->
    (event as? MetadataEvent)?.takeIf { (it.event as? E)?.let(matching) == true }?.let { (it.metadata["traces"] as? ZipkinTraces)?.traceId?.value }
}
