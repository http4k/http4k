package org.http4k.fanbelt.bus.postgres

import org.http4k.fanbelt.bus.BackplaneConnectFailed
import org.http4k.fanbelt.bus.BackplaneDisconnected
import org.http4k.fanbelt.bus.ChannelName
import org.http4k.fanbelt.bus.Topic
import org.http4k.fanbelt.bus.Transport
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.postgresql.PGConnection
import java.sql.Connection
import java.sql.SQLException
import java.time.Duration
import java.util.concurrent.TimeUnit.MILLISECONDS

/**
 * A Transport over Postgres LISTEN/NOTIFY.
 */
class PostgresTransport(
    private val connect: () -> Connection,
    private val channel: ChannelName = ChannelName.default,
    private val retryDelay: Duration = Duration.ofSeconds(1),
) : Transport {
    @Volatile
    private var running = false

    @Volatile
    private var listening: Connection? = null

    private var publishing: Connection? = null

    private lateinit var runtime: AppRuntime
    private lateinit var received: (Topic) -> Unit
    private lateinit var reconnected: () -> Unit

    @Synchronized
    override fun send(topics: Set<Topic>) {
        try {
            publisher().notify(topics)
        } catch (_: SQLException) {
            closePublisher()
            publisher().notify(topics)
        }
    }

    private fun publisher() = publishing ?: connect().apply { autoCommit = true }.also { publishing = it }

    private fun Connection.notify(topics: Set<Topic>) {
        prepareStatement("SELECT pg_notify(?, topic) FROM unnest(?) AS topic").use {
            it.setString(1, channel.value)
            it.setArray(2, createArrayOf("text", topics.map(Topic::value).toTypedArray()))
            it.execute()
        }
    }

    @Synchronized
    private fun closePublisher() {
        publishing?.runCatching { close() }
        publishing = null
    }

    override fun start(runtime: AppRuntime, received: (Topic) -> Unit, reconnected: () -> Unit) {
        this.runtime = runtime
        this.received = received
        this.reconnected = reconnected
        running = true
        runtime.scheduler.execute(::poll)
    }

    override fun close() {
        running = false
        listening?.close()
        closePublisher()
    }

    private fun poll() {
        if (!running) return
        val next = runCatching {
            val connection = listening ?: listen()
            val notifications = connection.unwrap(PGConnection::class.java).getNotifications(POLL_MILLIS)
            if (notifications.isNullOrEmpty()) {
                check(connection.isValid(5)) { "backplane connection lost" }
            } else {
                notifications.forEach { received(Topic.of(it.parameter)) }
            }
            Duration.ZERO
        }.getOrElse {
            runtime.events(if (listening == null) BackplaneConnectFailed(it) else BackplaneDisconnected(it))
            runCatching { listening?.close() }
            listening = null
            retryDelay
        }
        if (running) runtime.scheduler.schedule(::poll, next.toMillis(), MILLISECONDS)
    }

    private fun listen(): Connection {
        val connection = connect().apply { autoCommit = true }
        connection.createStatement().use { it.execute("LISTEN $channel") }
        listening = connection
        reconnected()
        return connection
    }
}

private const val POLL_MILLIS = 1000
