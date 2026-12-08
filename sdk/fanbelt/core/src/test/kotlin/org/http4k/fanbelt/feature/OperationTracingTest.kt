package org.http4k.fanbelt.feature

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import io.opentelemetry.api.common.AttributeKey.stringKey
import io.opentelemetry.api.trace.Span
import io.opentelemetry.sdk.OpenTelemetrySdk
import io.opentelemetry.sdk.testing.exporter.InMemorySpanExporter
import io.opentelemetry.sdk.trace.SdkTracerProvider
import io.opentelemetry.sdk.trace.data.SpanData
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor
import org.http4k.events.Event
import org.http4k.events.MetadataEvent
import org.http4k.fanbelt.events.Executed
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.input.FieldName
import org.http4k.fanbelt.store.memory.InMemoryDocumentStorage
import org.http4k.fanbelt.store.recordTenant
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.fanbelt.testing.infrastructure.TestScheduler
import org.http4k.filter.ZipkinTraces
import org.junit.jupiter.api.Test

class OperationTracingTest {
    private object Auction : Feature<Unit, String>({}) {
        val bid by operation { _, bidder, amount: Int ->
            when (bidder) {
                "seller" -> Denied
                "stranger" -> Hidden
                else -> if (amount > 100) Changes.none() else Rejected(FieldName.of("amount"), "too low")
            }
        }
    }

    private val spans = InMemorySpanExporter.create()
    private val openTelemetry = OpenTelemetrySdk.builder()
        .setTracerProvider(SdkTracerProvider.builder().addSpanProcessor(SimpleSpanProcessor.create(spans)).build())
        .build()
    private val events = mutableListOf<Event>()
    private val storage = InMemoryDocumentStorage().apply { recordTenant(TenantId.of("acme")) }
    private val acme = AppInfra(AppRuntime(scheduler = TestScheduler(), events = { events += it }, openTelemetry = openTelemetry)) { storage }
        .apply { start() }
        .scope(TenantId.of("acme"))

    @Test
    fun `an operation runs in a span of its own, inside the request, with its tenant and outcome`() {
        val request = inRequest { acme.execute(Auction.bid, "ann", 110) }

        val operation = operationSpan()
        assertThat(operation.traceId to operation.parentSpanId, equalTo(request.spanContext.traceId to request.spanContext.spanId))
        assertThat(operation.attributes.get(stringKey("fanbelt.tenant")), equalTo("acme"))
        assertThat(operation.attributes.get(stringKey("fanbelt.operation")), equalTo("bid"))
        assertThat(operation.attributes.get(stringKey("fanbelt.outcome")), equalTo("changes"))
    }

    @Test
    fun `a refused operation records how it was refused`() {
        inRequest {
            acme.execute(Auction.bid, "ann", 90)
            acme.execute(Auction.bid, "seller", 500)
            acme.execute(Auction.bid, "stranger", 500)
        }

        assertThat(
            spans.finishedSpanItems.filter { it.name == "operation bid" }.map { it.attributes.get(stringKey("fanbelt.outcome")) },
            equalTo(listOf("rejected", "denied", "hidden"))
        )
    }

    @Test
    fun `an operation outside any trace makes no span`() {
        acme.execute(Auction.bid, "ann", 110)

        assertThat(spans.finishedSpanItems, equalTo(emptyList()))
    }

    @Test
    fun `an operation's events are raised in its span`() {
        inRequest { acme.execute(Auction.bid, "ann", 110) }

        val executed = events.filterIsInstance<MetadataEvent>().single { it.event is Executed }
        assertThat((executed.metadata["traces"] as ZipkinTraces).spanId.value, equalTo(operationSpan().spanId))
    }

    private fun operationSpan(): SpanData = spans.finishedSpanItems.single { it.name == "operation bid" }

    private fun inRequest(block: () -> Unit): Span = openTelemetry.getTracer("test").spanBuilder("request").startSpan().also { request ->
        request.makeCurrent().use { block() }
        request.end()
    }
}
