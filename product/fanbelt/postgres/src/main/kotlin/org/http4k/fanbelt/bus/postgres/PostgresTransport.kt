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
import java.util.UUID
import javax.sql.DataSource

/**
 * A Transport over Postgres LISTEN/NOTIFY. It keeps two of the data source's connections while it runs: one listens, one sends.
 */
class PostgresTransport internal constructor(
    private val dataSource: DataSource,
    private val channel: ChannelName,
    private val retryDelay: Duration,
) : Transport {
    constructor(dataSource: DataSource, channel: ChannelName = ChannelName.default) : this(dataSource, channel, RETRY_DELAY)

    private val node = UUID.randomUUID().toString()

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

    private fun publisher() = publishing ?: dataSource.connection.apply { autoCommit = true }.also { publishing = it }

    private fun Connection.notify(topics: Set<Topic>) {
        prepareStatement("SELECT pg_notify(?, ? || ' ' || topic) FROM unnest(?) AS topic").use {
            it.setString(1, channel.value)
            it.setString(2, node)
            it.setArray(3, createArrayOf("text", topics.map(Topic::value).toTypedArray()))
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
                notifications.map { it.parameter.split(' ', limit = 2) }
                    .filter { (from) -> from != node }
                    .forEach { (_, topic) -> received(Topic.of(topic)) }
            }
            Duration.ZERO
        }.getOrElse {
            runtime.events(if (listening == null) BackplaneConnectFailed(it) else BackplaneDisconnected(it))
            runCatching { listening?.close() }
            listening = null
            retryDelay
        }
        if (running) runtime.scheduler.schedule(next, ::poll)
    }

    private fun listen(): Connection {
        val connection = dataSource.connection.apply { autoCommit = true }
        connection.createStatement().use { it.execute("LISTEN $channel") }
        listening = connection
        reconnected()
        return connection
    }
}

private const val POLL_MILLIS = 1000
private val RETRY_DELAY = Duration.ofSeconds(1)
