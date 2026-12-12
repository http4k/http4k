package org.http4k.fanbelt.infrastructure

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import dev.forkhandles.values.StringValue
import dev.forkhandles.values.StringValueFactory
import io.opentelemetry.api.trace.SpanKind.SERVER
import io.opentelemetry.sdk.OpenTelemetrySdk
import io.opentelemetry.sdk.metrics.SdkMeterProvider
import io.opentelemetry.sdk.testing.exporter.InMemoryMetricReader
import io.opentelemetry.sdk.testing.exporter.InMemorySpanExporter
import io.opentelemetry.sdk.trace.SdkTracerProvider
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor
import org.http4k.client.JavaHttpClient
import org.http4k.core.BodyMode.Stream
import org.http4k.core.Brotli
import org.http4k.core.ContentEncoding
import org.http4k.core.ContentType.Companion.IMAGE_PNG
import org.http4k.core.ContentType.Companion.TEXT_HTML
import org.http4k.core.Gzip
import org.http4k.core.HttpHandler
import org.http4k.core.Method.GET
import org.http4k.core.PolyHandler
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.INTERNAL_SERVER_ERROR
import org.http4k.core.Status.Companion.OK
import org.http4k.core.Uri
import org.http4k.events.HttpEvent
import org.http4k.events.ProtocolEvent
import org.http4k.events.ProtocolStatus
import org.http4k.fanbelt.acme
import org.http4k.fanbelt.events.RequestFailed
import org.http4k.fanbelt.feature.Changes
import org.http4k.fanbelt.feature.Feature
import org.http4k.fanbelt.store.memory.InMemoryDocumentStorage
import org.http4k.fanbelt.store.recordTenant
import org.http4k.fanbelt.testing.infrastructure.TestRuntime
import org.http4k.fanbelt.testing.infrastructure.TestScheduler
import org.http4k.lens.contentType
import org.http4k.server.Http4kServer
import org.http4k.server.Jetty
import org.http4k.server.PolyServerConfig
import org.http4k.sse.SseHandler
import org.http4k.sse.SseMessage.Data
import org.http4k.sse.SseResponse
import org.http4k.util.PortBasedTest
import org.http4k.websocket.WsHandler
import org.junit.jupiter.api.Test

private class OrderId private constructor(value: String) : StringValue(value) {
    companion object : StringValueFactory<OrderId>(::OrderId)
}

class NodeTest : PortBasedTest {
    private val log = mutableListOf<String>()

    private fun part(name: String) = object : Lifecycle {
        override fun start() {
            log += "start $name"
        }

        override fun close() {
            log += "close $name"
        }
    }

    private val page = Node(PolyHandler({ Response(OK).contentType(TEXT_HTML).body(PAGE) }), AppInfra(TestRuntime()))

    private val server = object : PolyServerConfig {
        override fun toServer(http: HttpHandler?, ws: WsHandler?, sse: SseHandler?) = object : Http4kServer {
            override fun start() = apply { log += "start server" }
            override fun stop() = apply { log += "stop server" }
            override fun port() = 0
        }
    }

    @Test
    fun `work starts in order before the server, and closes in reverse after it stops`() {
        val running = Node(PolyHandler(), AppInfra(TestRuntime()), work = listOf(AutoCloseable { log += "close scheduler" }, part("bus"), part("presence"), part("jobs")))
            .asServer(server)
            .start()

        running.stop()

        assertThat(log, equalTo(listOf(
            "start bus", "start presence", "start jobs", "start server",
            "stop server", "close jobs", "close presence", "close bus", "close scheduler",
        )))
    }

    @Test
    fun `one piece of work failing to close doesn't stop the rest closing`() {
        Node(PolyHandler(), AppInfra(TestRuntime()), work = listOf(part("first"), AutoCloseable { error("boom") }, part("last"))).close()

        assertThat(log, equalTo(listOf("close last", "close first")))
    }

    @Test
    fun `a node runs the jobs it is given`() {
        val charged = mutableListOf<String>()
        val orders = object : Feature<Unit, Unit>({}) {
            val charge by job(OrderId) { _, id -> charged += id.value }
            val checkout by operation { _, _, id: String -> Changes.of(charge.topic(OrderId.of(id))) }
        }
        val scheduler = TestScheduler()
        val infra = AppInfra(AppRuntime(scheduler = scheduler)) { InMemoryDocumentStorage().apply { recordTenant(acme) } }

        Node(PolyHandler(), infra, orders.charge).start()
        infra.scope(acme).execute(orders.checkout, "42")
        scheduler.runUntilIdle()

        assertThat(charged, equalTo(listOf("42")))
    }

    @Test
    fun `each request is traced and counted with the runtime's OpenTelemetry`() {
        val spans = InMemorySpanExporter.create()
        val metrics = InMemoryMetricReader.create()
        val openTelemetry = OpenTelemetrySdk.builder()
            .setTracerProvider(SdkTracerProvider.builder().addSpanProcessor(SimpleSpanProcessor.create(spans)).build())
            .setMeterProvider(SdkMeterProvider.builder().registerMetricReader(metrics).build())
            .build()
        val node = Node(PolyHandler({ Response(OK) }), AppInfra(TestRuntime(openTelemetry = openTelemetry)))

        node.handler.http!!(Request(GET, "/"))

        assertThat(spans.finishedSpanItems.map { it.kind }, equalTo(listOf(SERVER)))
        assertThat(
            metrics.collectAllMetrics().filter { it.name == "http.server.request.count" }.flatMap { it.longSumData.points }.sumOf { it.value },
            equalTo(1L)
        )
    }

    @Test
    fun `each request is reported to the runtime's events`() {
        val runtime = TestRuntime()
        val node = Node(PolyHandler({ Response(OK) }), AppInfra(runtime))

        node.handler.http!!(Request(GET, "/orders"))

        assertThat(
            runtime.events.filterIsInstance<ProtocolEvent.Incoming>(),
            equalTo(listOf(HttpEvent.Incoming(Uri.of("/orders"), GET, OK, 0, "orders")))
        )
    }

    @Test
    fun `a request that throws is reported as a failure, and answered 500`() {
        val runtime = TestRuntime()
        val broken = IllegalStateException("broken")
        val node = Node(PolyHandler({ throw broken }), AppInfra(runtime))

        assertThat(node.handler.http!!(Request(GET, "/orders")).status, equalTo(INTERNAL_SERVER_ERROR))

        assertThat(runtime.events.filterIsInstance<RequestFailed>(), equalTo(listOf(RequestFailed(broken))))
        assertThat(
            runtime.events.filterIsInstance<ProtocolEvent.Incoming>().map { it.status },
            equalTo(listOf<ProtocolStatus>(INTERNAL_SERVER_ERROR))
        )
    }

    @Test
    fun `a page is sent brotli compressed to a client that accepts it`() {
        val response = page.handler.http!!(Request(GET, "/").header("accept-encoding", "br"))

        assertThat(response.header("content-encoding"), equalTo("br"))
        assertThat(String(ContentEncoding.Brotli().decoder(response.body.stream).readBytes()), equalTo(PAGE))
    }

    @Test
    fun `a page is sent gzip compressed to a client that accepts only gzip`() {
        val response = page.handler.http!!(Request(GET, "/").header("accept-encoding", "gzip"))

        assertThat(response.header("content-encoding"), equalTo("gzip"))
        assertThat(String(ContentEncoding.Gzip().decoder(response.body.stream).readBytes()), equalTo(PAGE))
    }

    @Test
    fun `a body of a type that is already compressed is sent as it is`() {
        val image = Node(PolyHandler({ Response(OK).contentType(IMAGE_PNG).body("png bytes") }), AppInfra(TestRuntime()))

        val response = image.handler.http!!(Request(GET, "/").header("accept-encoding", "br"))

        assertThat(response.header("content-encoding"), equalTo(null))
        assertThat(response.bodyString(), equalTo("png bytes"))
    }

    @Test
    fun `a stream is sent brotli compressed to a client that accepts it`() {
        val stream = Node(PolyHandler(sse = { SseResponse(OK) { it.send(Data("a patch")).close() } }), AppInfra(TestRuntime()))

        stream.asServer(Jetty(0)).start().use { server ->
            val response = JavaHttpClient(responseBodyMode = Stream)(
                Request(GET, "http://localhost:${server.port()}/").header("accept", "text/event-stream").header("accept-encoding", "br")
            )

            assertThat(response.header("content-encoding"), equalTo("br"))
            assertThat(String(ContentEncoding.Brotli().decoder(response.body.stream).readBytes()), equalTo("data:a patch\n\n"))
        }
    }
}

private const val PAGE = "<html><body>a page</body></html>"
