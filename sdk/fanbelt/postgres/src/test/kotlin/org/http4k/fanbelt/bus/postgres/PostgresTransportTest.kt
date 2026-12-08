package org.http4k.fanbelt.bus.postgres

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.fanbelt.bus.ChannelName
import org.http4k.fanbelt.bus.Topic
import org.http4k.fanbelt.bus.TransportContract
import org.http4k.fanbelt.eventually
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.infrastructure.VirtualThreadScheduler
import org.http4k.fanbelt.store.CountingDataSource
import org.http4k.fanbelt.store.postgres.postgresUrl
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.postgresql.ds.PGSimpleDataSource
import java.sql.Connection
import java.sql.DriverManager
import java.time.Duration
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import javax.sql.DataSource

class PostgresTransportTest : TransportContract() {
    private val scheduler = VirtualThreadScheduler()

    @AfterEach
    fun stop() {
        scheduler.close()
    }

    private fun postgres(app: String? = null) = PGSimpleDataSource().apply { setURL(app?.let { "$postgresUrl&ApplicationName=$it" } ?: postgresUrl) }

    override fun transport() = PostgresTransport(postgres("transport"), ChannelName.default, Duration.ofMillis(50))

    @Test
    fun `topics sent together share one connection`() {
        val connects = CountingDataSource(postgres())
        val transport = PostgresTransport(connects)

        transport.send((1..5).map { Topic.of("acme/t$it") }.toSet())

        assertThat(connects.opened, equalTo(1))
    }

    @Test
    fun `publishes share one connection`() {
        val connects = CountingDataSource(postgres())
        PostgresTransport(connects).use { transport ->
            transport.send(setOf(Topic.of("acme/first")))
            transport.send(setOf(Topic.of("acme/second")))
        }

        assertThat(connects.opened, equalTo(1))
    }

    @Test
    fun `connections that don't autocommit still deliver`() {
        val heard = CopyOnWriteArrayList<Topic>()
        val base = postgres()
        val manual = object : DataSource by base {
            override fun getConnection(): Connection = base.connection.apply { autoCommit = false }
        }
        val listener = PostgresTransport(manual).apply { start(AppRuntime(scheduler = scheduler).withEvents {}, { heard += it }, {}) }
        val sent = Topic.of("acme/${UUID.randomUUID()}")

        try {
            eventually {
                PostgresTransport(manual).use { it.send(setOf(sent)) }
                Thread.sleep(20)
                sent in heard
            }
        } finally {
            listener.close()
        }
    }

    override fun dropConnections() {
        DriverManager.getConnection(postgresUrl).use { connection ->
            connection.createStatement().use { it.execute("select pg_terminate_backend(pid) from pg_stat_activity where application_name = 'transport'") }
        }
    }
}
