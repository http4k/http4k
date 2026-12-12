package org.http4k.fanbelt.infrastructure

import org.http4k.core.Brotli
import org.http4k.core.ContentEncoding
import org.http4k.core.ContentType
import org.http4k.core.ContentType.Companion.APPLICATION_JSON
import org.http4k.core.ContentType.Companion.TEXT_EVENT_STREAM
import org.http4k.core.ContentType.Companion.TEXT_HTML
import org.http4k.core.ContentType.Companion.TEXT_PLAIN
import org.http4k.core.Gzip
import org.http4k.core.PolyHandler
import org.http4k.core.then
import org.http4k.events.HttpEvent
import org.http4k.events.SseEvent
import org.http4k.events.WsEvent
import org.http4k.fanbelt.job.Job
import org.http4k.fanbelt.job.Jobs
import org.http4k.filter.OpenTelemetryMetrics
import org.http4k.filter.OpenTelemetryTracing
import org.http4k.filter.PolyFilters
import org.http4k.filter.compressibleContentTypes
import org.http4k.metrics.Http4kOpenTelemetry.INSTRUMENTATION_NAME
import org.http4k.server.Http4kServer
import org.http4k.server.PolyServerConfig
import org.http4k.server.asServer

/**
 * A running app: its handler, traced and metered with its runtime's OpenTelemetry, reported to its runtime's events and compressed, its infra, the jobs it runs, and any other work in the background.
 */
class Node(handler: PolyHandler, infra: AppInfra, vararg jobs: Job<*>, work: List<AutoCloseable> = emptyList()) : Lifecycle {
    private val parts = listOf(infra.runtime, infra, Jobs(infra, *jobs)) + work

    val handler = infra.runtime.openTelemetry.meterProvider.get(INSTRUMENTATION_NAME).let { meter ->
        PolyFilters.OpenTelemetryTracing(infra.runtime.openTelemetry)
            .then(
                PolyFilters.ReportTransaction(
                    infra.runtime.clock,
                    recordHttpFn = { infra.runtime.events(HttpEvent.Incoming(it)) },
                    recordSseFn = { infra.runtime.events(SseEvent.Incoming(it)) },
                    recordWsFn = { infra.runtime.events(WsEvent.Incoming(it)) },
                )
            )
            .then(PolyFilters.OpenTelemetryMetrics.RequestCounter(meter, clock = infra.runtime.clock))
            .then(PolyFilters.OpenTelemetryMetrics.RequestTimer(meter, clock = infra.runtime.clock))
            .then(PolyFilters.Compression(ContentEncoding.Brotli(), ContentEncoding.Gzip(), shouldCompress = compressible))
            .then(if (infra.dev) DebugPanel.then(handler) else handler)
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

private val compressible = compressibleContentTypes(
    TEXT_HTML, TEXT_EVENT_STREAM, TEXT_PLAIN, APPLICATION_JSON,
    ContentType("text/css"), ContentType("text/javascript"), ContentType("image/svg+xml"),
)
