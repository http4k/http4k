package org.http4k.fanbelt.events

import io.opentelemetry.api.GlobalOpenTelemetry
import io.opentelemetry.api.OpenTelemetry
import org.http4k.events.AutoMarshallingEvents
import org.http4k.events.AutoOpenTelemetryEvents
import org.http4k.events.Events
import org.http4k.events.and

/**
 * Fanbelt's default events: JSON to stdout, and to OpenTelemetry, on the current span or as a log record when there is none.
 */
fun FanbeltEvents(openTelemetry: OpenTelemetry = GlobalOpenTelemetry.get()): Events =
    AutoMarshallingEvents(EventsJson).and(AutoOpenTelemetryEvents(EventsJson, openTelemetry))
