package org.http4k.fanbelt.infrastructure

import io.opentelemetry.api.GlobalOpenTelemetry
import io.opentelemetry.api.OpenTelemetry
import org.http4k.client.JavaHttpClient
import org.http4k.core.HttpHandler
import org.http4k.core.then
import org.http4k.events.AddOpenTelemetryTraces
import org.http4k.events.EventFilters
import org.http4k.events.Events
import org.http4k.events.HttpEvent
import org.http4k.events.then
import org.http4k.fanbelt.bus.Subscription
import org.http4k.fanbelt.events.FanbeltEvents
import org.http4k.filter.ClientFilters
import org.http4k.filter.OpenTelemetryTracing
import org.http4k.filter.ResponseFilters
import java.security.SecureRandom
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.Random

/**
 * The clock, randomness, events, scheduler, outbound HTTP and OpenTelemetry an app uses.
 */
interface AppRuntime : Lifecycle {
    val clock: Clock
    val random: Random
    val events: Events
    val scheduler: FanbeltScheduler
    val http: HttpHandler
    val openTelemetry: OpenTelemetry

    override fun close() = scheduler.close()

    fun withEvents(events: Events): AppRuntime = Decorated(this, events, http)

    fun withHttp(http: HttpHandler): AppRuntime = Decorated(this, events, http)

    companion object {
        operator fun invoke(
            clock: Clock = Clock.systemUTC(),
            random: Random = SecureRandom(),
            openTelemetry: OpenTelemetry = GlobalOpenTelemetry.get(),
            events: Events = FanbeltEvents(openTelemetry),
            scheduler: FanbeltScheduler = VirtualThreadScheduler(),
            http: HttpHandler = JavaHttpClient(),
        ): AppRuntime = object : AppRuntime {
            override val clock = clock
            override val random = random
            override val events = EventFilters.AddTimestamp(clock)
                .then(EventFilters.AddEventName())
                .then(EventFilters.AddOpenTelemetryTraces())
                .then(events)
            override val scheduler = scheduler
            override val http = ClientFilters.OpenTelemetryTracing(openTelemetry)
                .then(ResponseFilters.ReportHttpTransaction(clock) { this.events(HttpEvent.Outgoing(it)) })
                .then(http)
            override val openTelemetry = openTelemetry
        }
    }
}

/**
 * A runtime with its events or outbound HTTP replaced. It holds the runtime it was made from, not a delegate of it, so a later decoration builds on this one.
 */
private class Decorated(private val base: AppRuntime, override val events: Events, override val http: HttpHandler) : AppRuntime {
    override val clock: Clock get() = base.clock
    override val random: Random get() = base.random
    override val scheduler: FanbeltScheduler get() = base.scheduler
    override val openTelemetry: OpenTelemetry get() = base.openTelemetry

    override fun close() = base.close()
}

internal const val INSTRUMENTATION_NAME = "org.http4k.fanbelt"

internal fun AppRuntime.at(at: Instant, task: () -> Unit): Subscription {
    val now = clock.instant()
    return scheduler.schedule(Duration.between(now, maxOf(at, now)), task)
}
