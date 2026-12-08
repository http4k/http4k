package org.http4k.fanbelt.presence

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import dev.forkhandles.values.NonBlankStringValueFactory
import dev.forkhandles.values.StringValue
import io.opentelemetry.api.common.AttributeKey.booleanKey
import io.opentelemetry.api.common.AttributeKey.stringKey
import io.opentelemetry.api.trace.Span
import io.opentelemetry.sdk.OpenTelemetrySdk
import io.opentelemetry.sdk.testing.exporter.InMemorySpanExporter
import io.opentelemetry.sdk.trace.SdkTracerProvider
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor
import org.http4k.fanbelt.feature.Feature
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.store.memory.InMemoryDocumentStorage
import org.http4k.fanbelt.store.recordTenant
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.fanbelt.testing.infrastructure.TestScheduler
import org.junit.jupiter.api.Test

class PresenceTracingTest {
    private class Who private constructor(value: String) : StringValue(value) {
        companion object : NonBlankStringValueFactory<Who>(::Who)
    }

    private class Cell private constructor(value: String) : StringValue(value) {
        companion object : NonBlankStringValueFactory<Cell>(::Cell)
    }

    private object Sheet : Feature<Unit, Unit>({}) {
        val cursor by presence(Who, carrying = Cell)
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
    fun `joining a presence runs in a span inside the request, with its tenant and presence`() {
        val request = inRequest { acme.join(Sheet.cursor, Who.of("ann")) }

        val join = spans.finishedSpanItems.single { it.name == "presence join cursor" }
        assertThat(join.traceId to join.parentSpanId, equalTo(request.spanContext.traceId to request.spanContext.spanId))
        assertThat(join.attributes.get(stringKey("fanbelt.tenant")), equalTo("acme"))
        assertThat(join.attributes.get(stringKey("fanbelt.presence")), equalTo("cursor"))
    }

    @Test
    fun `carrying a value records whether the member was present to carry it`() {
        inRequest {
            acme.carry(Sheet.cursor, Who.of("bob"), Cell.of("A1"))
            acme.join(Sheet.cursor, Who.of("ann"))
            acme.carry(Sheet.cursor, Who.of("ann"), Cell.of("B2"))
        }

        assertThat(
            spans.finishedSpanItems.filter { it.name == "presence carry cursor" }.map { it.attributes.get(booleanKey("fanbelt.present")) },
            equalTo(listOf(false, true))
        )
    }

    private fun inRequest(block: () -> Unit): Span = openTelemetry.getTracer("test").spanBuilder("request").startSpan().also { request ->
        request.makeCurrent().use { block() }
        request.end()
    }
}
