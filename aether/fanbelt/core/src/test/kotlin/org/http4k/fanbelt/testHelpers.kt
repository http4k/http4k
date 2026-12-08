package org.http4k.fanbelt

import dev.forkhandles.values.NonBlankStringValueFactory
import dev.forkhandles.values.StringValue
import io.opentelemetry.api.trace.Span
import io.opentelemetry.api.trace.SpanId
import io.opentelemetry.api.trace.TraceId
import io.opentelemetry.sdk.OpenTelemetrySdk
import io.opentelemetry.sdk.testing.exporter.InMemorySpanExporter
import io.opentelemetry.sdk.trace.IdGenerator
import io.opentelemetry.sdk.trace.SdkTracerProvider
import io.opentelemetry.sdk.trace.data.SpanData
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor
import org.http4k.events.Event
import org.http4k.events.Events
import org.http4k.events.MetadataEvent
import org.http4k.fanbelt.bus.Topic
import org.http4k.fanbelt.bus.Transport
import org.http4k.fanbelt.infrastructure.AppRuntime
import java.util.Random
import java.util.concurrent.CopyOnWriteArrayList

class Who private constructor(value: String) : StringValue(value) {
    companion object : NonBlankStringValueFactory<Who>(::Who)
}

class Cell private constructor(value: String) : StringValue(value) {
    companion object : NonBlankStringValueFactory<Cell>(::Cell)
}

/**
 * Records each event into the list without its metadata, so tests can match the events themselves.
 */
fun recordingBareEvents(into: MutableList<Event>): Events = { into += if (it is MetadataEvent) it.event else it }

/**
 * An OpenTelemetry that keeps every finished span. Its ids come from a seeded random, so they are the same on every run.
 */
class Tracing(random: Random = Random(0)) {
    private val exporter = InMemorySpanExporter.create()

    private val ids = object : IdGenerator {
        override fun generateSpanId() = SpanId.fromLong(random.nextLong())
        override fun generateTraceId() = TraceId.fromLongs(random.nextLong(), random.nextLong())
    }

    val openTelemetry: OpenTelemetrySdk = OpenTelemetrySdk.builder()
        .setTracerProvider(SdkTracerProvider.builder().setIdGenerator(ids).addSpanProcessor(SimpleSpanProcessor.create(exporter)).build())
        .build()

    val finished: List<SpanData> get() = exporter.finishedSpanItems

    fun inRequest(block: () -> Unit): Span = openTelemetry.getTracer("test").spanBuilder("request").startSpan().also { request ->
        request.makeCurrent().use { block() }
        request.end()
    }
}

/**
 * A transport that sends nothing, and reconnects only when the test says so.
 */
class ReconnectingTransport : Transport {
    private val reconnected = CopyOnWriteArrayList<() -> Unit>()

    override fun send(topics: Set<Topic>) {}

    override fun start(runtime: AppRuntime, received: (Topic) -> Unit, reconnected: () -> Unit) {
        this.reconnected += reconnected
    }

    override fun close() {}

    fun reconnect() = reconnected.single()()
}
