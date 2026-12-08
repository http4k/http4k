package org.http4k.fanbelt.infrastructure

import org.http4k.core.PolyHandler
import org.http4k.core.then
import org.http4k.fanbelt.job.Job
import org.http4k.fanbelt.job.Jobs
import org.http4k.filter.OpenTelemetryMetrics
import org.http4k.filter.OpenTelemetryTracing
import org.http4k.filter.PolyFilters
import org.http4k.metrics.Http4kOpenTelemetry.INSTRUMENTATION_NAME
import org.http4k.server.Http4kServer
import org.http4k.server.PolyServerConfig
import org.http4k.server.asServer

/**
 * A running app: its handler, traced and metered with its runtime's OpenTelemetry, its infra, the jobs it runs, and any other work in the background.
 */
class Node(handler: PolyHandler, infra: AppInfra, vararg jobs: Job<*>, work: List<AutoCloseable> = emptyList()) : Lifecycle {
    private val parts = listOf(infra.runtime, infra, Jobs(infra, *jobs)) + work

    val handler = infra.runtime.openTelemetry.meterProvider.get(INSTRUMENTATION_NAME).let { meter ->
        PolyFilters.OpenTelemetryTracing(infra.runtime.openTelemetry)
            .then(PolyFilters.OpenTelemetryMetrics.RequestCounter(meter, clock = infra.runtime.clock))
            .then(PolyFilters.OpenTelemetryMetrics.RequestTimer(meter, clock = infra.runtime.clock))
            .then(handler)
    }

    override fun start() = parts.filterIsInstance<Lifecycle>().forEach(Lifecycle::start)

    override fun close() = parts.reversed().forEach { runCatching { it.close() } }

    fun asServer(config: PolyServerConfig): Http4kServer = object : Http4kServer {
        private val server = handler.asServer(config)

        override fun start() = apply {
            this@Node.start()
            server.start()
        }

        override fun stop() = apply {
            server.stop()
            this@Node.close()
        }

        override fun port() = server.port()
    }
}
