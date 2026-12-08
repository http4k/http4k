package org.http4k.fanbelt.state

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import dev.forkhandles.values.NonBlankStringValueFactory
import dev.forkhandles.values.StringValue
import io.opentelemetry.api.common.AttributeKey.stringKey
import io.opentelemetry.api.trace.Span
import io.opentelemetry.sdk.OpenTelemetrySdk
import io.opentelemetry.sdk.testing.exporter.InMemorySpanExporter
import io.opentelemetry.sdk.trace.SdkTracerProvider
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor
import org.http4k.fanbelt.feature.ActorKey
import org.http4k.fanbelt.feature.Allowed
import org.http4k.fanbelt.feature.Denied
import org.http4k.fanbelt.feature.Feature
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.store.memory.InMemoryDocumentStorage
import org.http4k.fanbelt.store.recordTenant
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.fanbelt.testing.infrastructure.TestScheduler
import org.junit.jupiter.api.Test

class ReadTracingTest {
    private class Who private constructor(value: String) : StringValue(value) {
        companion object : NonBlankStringValueFactory<Who>(::Who)
    }

    private object Notes : Feature<Unit, String>({}) {
        val count by state { _ -> 3 }
        val here by presence(Who)
        val pinboard by rule { _, reader -> if (reader == "sam") Allowed("pinned") else Denied }
    }

    private val spans = InMemorySpanExporter.create()
    private val openTelemetry = OpenTelemetrySdk.builder()
        .setTracerProvider(SdkTracerProvider.builder().addSpanProcessor(SimpleSpanProcessor.create(spans)).build())
        .build()
    private val storage = InMemoryDocumentStorage().apply { recordTenant(TenantId.of("acme")) }
    private val acme = AppInfra(AppRuntime(scheduler = TestScheduler(), openTelemetry = openTelemetry)) { storage }
        .apply { start() }
        .scope(TenantId.of("acme"))

    @Test
    fun `a state read runs in a span named for the state, inside the request, with its tenant`() {
        val request = inRequest { acme.read(Notes.count) }

        val read = spans.finishedSpanItems.single { it.name == "read count" }
        assertThat(read.traceId to read.parentSpanId, equalTo(request.spanContext.traceId to request.spanContext.spanId))
        assertThat(read.attributes.get(stringKey("fanbelt.tenant")), equalTo("acme"))
        assertThat(read.attributes.get(stringKey("fanbelt.state")), equalTo("count"))
    }

    @Test
    fun `a rule read records the access it found`() {
        inRequest {
            acme.read(Notes.pinboard, ActorKey("sam", Unit))
            acme.read(Notes.pinboard, ActorKey("ann", Unit))
        }

        assertThat(
            spans.finishedSpanItems.filter { it.name == "read pinboard" }.map { it.attributes.get(stringKey("fanbelt.access")) },
            equalTo(listOf("allowed", "denied"))
        )
    }

    @Test
    fun `reading a presence runs in a span named for it`() {
        acme.join(Notes.here, Who.of("ann"))

        inRequest { acme.read(Notes.here) }

        val read = spans.finishedSpanItems.single { it.name == "read here" }
        assertThat(read.attributes.get(stringKey("fanbelt.state")), equalTo("here"))
    }

    @Test
    fun `reading several states together is one span`() {
        inRequest { acme.reading { ctx -> ctx.read(Notes.count) + ctx.read(Notes.count) } }

        assertThat(spans.finishedSpanItems.map { it.name }, equalTo(listOf("read", "request")))
    }

    @Test
    fun `a read outside any trace makes no span`() {
        acme.read(Notes.count)

        assertThat(spans.finishedSpanItems, equalTo(emptyList()))
    }

    private fun inRequest(block: () -> Unit): Span = openTelemetry.getTracer("test").spanBuilder("request").startSpan().also { request ->
        request.makeCurrent().use { block() }
        request.end()
    }
}
