package org.http4k.fanbelt.job

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import dev.forkhandles.values.StringValue
import dev.forkhandles.values.StringValueFactory
import io.opentelemetry.api.trace.Span
import io.opentelemetry.api.trace.SpanKind.CLIENT
import io.opentelemetry.sdk.OpenTelemetrySdk
import io.opentelemetry.sdk.testing.exporter.InMemorySpanExporter
import io.opentelemetry.sdk.trace.SdkTracerProvider
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor
import org.http4k.core.HttpHandler
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.OK
import org.http4k.fanbelt.feature.Changes
import org.http4k.fanbelt.feature.Feature
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.store.memory.InMemoryDocumentStorage
import org.http4k.fanbelt.store.recordTenant
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.fanbelt.testing.infrastructure.TestScheduler
import org.junit.jupiter.api.Test

class JobTracingTest {
    class OrderId private constructor(value: String) : StringValue(value) {
        companion object : StringValueFactory<OrderId>(::OrderId)
    }

    private class Orders(http: HttpHandler) : Feature<Unit, Unit>({}) {
        val charge by job(OrderId) { _, id -> http(Request(GET, "https://cards.test/charge/$id")) }
        val checkout by operation { _, _, id: String -> Changes.of(charge.topic(OrderId.of(id))) }
    }

    private val spans = InMemorySpanExporter.create()
    private val openTelemetry = OpenTelemetrySdk.builder()
        .setTracerProvider(SdkTracerProvider.builder().addSpanProcessor(SimpleSpanProcessor.create(spans)).build())
        .build()
    private val scheduler = TestScheduler()
    private val storage = InMemoryDocumentStorage().apply { recordTenant(TenantId.of("acme")) }
    private val infra = AppInfra(
        AppRuntime(clock = scheduler.clock, scheduler = scheduler, http = { Response(OK) }, openTelemetry = openTelemetry)
    ) { storage }.apply { start() }
    private val acme = infra.scope(TenantId.of("acme"))
    private val orders = Orders(infra.runtime.http).also { Jobs(infra, it.charge).start() }

    @Test
    fun `a job runs in the trace of the operation that named it, and its outbound calls are in the job`() {
        named("42")

        scheduler.runUntilIdle()

        val job = spans.finishedSpanItems.single { it.name == "job charge" }
        val checkout = spans.finishedSpanItems.single { it.name == "operation checkout" }
        assertThat(job.traceId to job.parentSpanId, equalTo(checkout.traceId to checkout.spanId))
        assertThat(spans.finishedSpanItems.filter { it.kind == CLIENT }.map { it.parentSpanId }, equalTo(listOf(job.spanId)))
    }

    @Test
    fun `a job named again before it runs runs in the trace of the latest operation`() {
        named("42")
        val latest = named("42")

        scheduler.runUntilIdle()

        val job = spans.finishedSpanItems.single { it.name == "job charge" }
        val checkout = spans.finishedSpanItems.single { it.name == "operation checkout" && it.traceId == latest.spanContext.traceId }
        assertThat(job.traceId to job.parentSpanId, equalTo(checkout.traceId to checkout.spanId))
    }

    @Test
    fun `a job named outside any trace runs in a trace of its own`() {
        acme.execute(orders.checkout, "42")

        scheduler.runUntilIdle()

        val job = spans.finishedSpanItems.single { it.name == "job charge" }
        assertThat(job.parentSpanContext.isValid, equalTo(false))
    }

    private fun named(id: String): Span = openTelemetry.getTracer("test").spanBuilder("request").startSpan().also { request ->
        request.makeCurrent().use { acme.execute(orders.checkout, id) }
        request.end()
    }
}
