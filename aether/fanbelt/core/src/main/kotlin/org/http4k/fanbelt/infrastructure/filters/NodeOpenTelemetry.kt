package org.http4k.fanbelt.infrastructure.filters

import org.http4k.core.PolyFilter
import org.http4k.core.then
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.filter.OpenTelemetryMetrics
import org.http4k.filter.OpenTelemetryTracing
import org.http4k.filter.PolyFilters
import org.http4k.metrics.Http4kOpenTelemetry

fun FanbeltOpenTelemetry(infra: AppInfra): PolyFilter {
    val otelMeter = infra.runtime.openTelemetry.meterProvider.get(Http4kOpenTelemetry.INSTRUMENTATION_NAME)

    return PolyFilters.OpenTelemetryTracing(infra.runtime.openTelemetry)
        .then(PolyFilters.OpenTelemetryMetrics.RequestCounter(otelMeter, clock = infra.runtime.clock))
        .then(PolyFilters.OpenTelemetryMetrics.RequestTimer(otelMeter, clock = infra.runtime.clock))
}
