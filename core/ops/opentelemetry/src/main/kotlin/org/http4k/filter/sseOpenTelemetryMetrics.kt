package org.http4k.filter

import io.opentelemetry.api.common.AttributeKey
import io.opentelemetry.api.common.Attributes
import io.opentelemetry.api.metrics.Meter
import org.http4k.core.SseTransaction
import org.http4k.metrics.Http4kOpenTelemetry
import org.http4k.metrics.SseMetricsDefaults
import org.http4k.metrics.SseMetricsDefaults.Companion.server
import org.http4k.sse.SseFilter
import java.time.Clock
import java.time.Clock.systemUTC

/**
 * OpenTelemetry metrics for SSE: a stream is counted when it connects, and timed from connect to close.
 */
class OpenTelemetrySseMetrics(private val defaults: SseMetricsDefaults) {

    fun RequestTimer(
        meter: Meter = Http4kOpenTelemetry.meter,
        name: String = defaults.timerDescription.first,
        description: String = defaults.timerDescription.second,
        labeler: SseTransactionLabeler = defaults.labeler,
        clock: Clock = systemUTC()
    ): SseFilter {
        val meterInstance = meter.histogramBuilder(name)
            .setDescription(description).setUnit("ms").build()

        return ResponseFilters.ReportSseTransaction(
            clock,
            labeler,
            onCloseFn = { tx -> meterInstance.record(tx.duration.toMillis().toDouble(), tx.attributes()) }
        ) {}
    }

    fun RequestCounter(
        meter: Meter = Http4kOpenTelemetry.meter,
        name: String = defaults.counterDescription.first,
        description: String = defaults.counterDescription.second,
        labeler: SseTransactionLabeler = defaults.labeler,
        clock: Clock = systemUTC()
    ): SseFilter {
        val counterInstance = meter.counterBuilder(name)
            .setDescription(description).setUnit("1").build()

        return ResponseFilters.ReportSseTransaction(clock, labeler) { tx -> counterInstance.add(1, tx.attributes()) }
    }
}

private fun SseTransaction.attributes() = Attributes.builder()
    .apply { labels.forEach { put(AttributeKey.stringKey(it.key), it.value) } }
    .build()

val ServerFilters.OpenTelemetrySseMetrics get() = OpenTelemetrySseMetrics(server)
