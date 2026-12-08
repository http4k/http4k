package org.http4k.filter

import io.opentelemetry.api.metrics.Meter
import org.http4k.core.PolyFilter
import org.http4k.core.PolyHandler
import org.http4k.metrics.Http4kOpenTelemetry
import org.http4k.metrics.MetricsDefaults
import org.http4k.metrics.SseMetricsDefaults
import org.http4k.routing.thenPoly
import java.time.Clock
import java.time.Clock.systemUTC

/**
 * OpenTelemetry metrics for PolyHandler: HTTP requests and SSE streams go into the same metrics.
 */
class PolyOpenTelemetryMetrics(private val http: MetricsDefaults, private val sse: SseMetricsDefaults) {

    fun RequestTimer(
        meter: Meter = Http4kOpenTelemetry.meter,
        name: String = http.timerDescription.first,
        description: String = http.timerDescription.second,
        httpLabeler: HttpTransactionLabeler = http.labeler,
        sseLabeler: SseTransactionLabeler = sse.labeler,
        clock: Clock = systemUTC()
    ) = PolyFilter { next ->
        PolyHandler(
            http = next.http?.let {
                OpenTelemetryMetrics(http).RequestTimer(meter, name, description, httpLabeler, clock).thenPoly(it)
            },
            sse = next.sse?.let {
                OpenTelemetrySseMetrics(sse).RequestTimer(meter, name, description, sseLabeler, clock).thenPoly(it)
            }
        )
    }

    fun RequestCounter(
        meter: Meter = Http4kOpenTelemetry.meter,
        name: String = http.counterDescription.first,
        description: String = http.counterDescription.second,
        httpLabeler: HttpTransactionLabeler = http.labeler,
        sseLabeler: SseTransactionLabeler = sse.labeler,
        clock: Clock = systemUTC()
    ) = PolyFilter { next ->
        PolyHandler(
            http = next.http?.let {
                OpenTelemetryMetrics(http).RequestCounter(meter, name, description, httpLabeler, clock).thenPoly(it)
            },
            sse = next.sse?.let {
                OpenTelemetrySseMetrics(sse).RequestCounter(meter, name, description, sseLabeler, clock).thenPoly(it)
            }
        )
    }
}

val PolyFilters.OpenTelemetryMetrics get() = PolyOpenTelemetryMetrics(MetricsDefaults.server, SseMetricsDefaults.server)
