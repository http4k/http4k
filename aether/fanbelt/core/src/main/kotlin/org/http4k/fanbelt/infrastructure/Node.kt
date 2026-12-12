package org.http4k.fanbelt.infrastructure

import org.http4k.core.PolyHandler
import org.http4k.core.then
import org.http4k.fanbelt.infrastructure.filters.DebugPanel
import org.http4k.fanbelt.infrastructure.filters.FanbeltOpenTelemetry
import org.http4k.fanbelt.infrastructure.filters.ReportFailures
import org.http4k.fanbelt.infrastructure.filters.ReportTransaction
import org.http4k.fanbelt.infrastructure.filters.StandardCompression
import org.http4k.fanbelt.job.Job
import org.http4k.fanbelt.job.Jobs
import org.http4k.server.Http4kServer
import org.http4k.server.PolyServerConfig
import org.http4k.server.asServer

/**
 * A running app: its handler, traced and metered with its runtime's OpenTelemetry, compressed, and with each transaction and failure reported to its runtime's events, its infra, the jobs it runs, and any other work in the background.
 */
class Node(handler: PolyHandler, infra: AppInfra, vararg jobs: Job<*>, work: List<AutoCloseable> = emptyList()) : Lifecycle {
    private val parts = listOf(infra.runtime, infra, Jobs(infra, *jobs)) + work

    val handler = FanbeltOpenTelemetry(infra)
        .then(ReportTransaction(infra))
        .then(StandardCompression())
        .then(ReportFailures(infra))
        .then(DebugPanel(infra))
        .then(handler)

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

