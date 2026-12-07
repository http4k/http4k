package sl4k

import io.opentelemetry.api.OpenTelemetry
import org.http4k.core.then
import org.http4k.events.EventFilters
import org.http4k.events.then
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.events.AddOpenTelemetryTraces
import org.http4k.filter.ClientFilters
import org.http4k.filter.OpenTelemetryTracing

/**
 * The runtime with each event marked with the current trace, and each outbound call traced.
 */
fun AppRuntime.traced(openTelemetry: OpenTelemetry): AppRuntime =
    withEvents(EventFilters.AddOpenTelemetryTraces().then(events))
        .withHttp(ClientFilters.OpenTelemetryTracing(openTelemetry).then(http))
