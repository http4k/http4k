package org.http4k.fanbelt.presence.redis

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import io.lettuce.core.RedisClient
import org.http4k.core.Uri
import org.http4k.fanbelt.bus.Topic
import org.http4k.fanbelt.presence.ConnectionId
import org.http4k.fanbelt.presence.PresenceBackendContract
import org.http4k.fanbelt.presence.PresenceConnection
import org.http4k.fanbelt.presence.PresenceMember
import org.http4k.fanbelt.redis.RedisSupplier
import org.http4k.fanbelt.redisUrl
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant
import java.util.UUID

class RedisPresenceBackendTest : PresenceBackendContract() {

    override fun backend(): RedisPresenceBackend = RedisPresenceBackend(Uri.of(redisUrl), KeyPrefix.of("presence-${UUID.randomUUID()}"))

    @Test
    fun `nodes sharing a Redis sweep once per window between them`() {
        val prefix = KeyPrefix.of("presence-${UUID.randomUUID()}")
        val (first, second) = List(2) { RedisPresenceBackend(RedisSupplier.Owned(Uri.of(redisUrl)), prefix, WINDOW).apply { start() } }
        val room = Topic.of("room-${UUID.randomUUID()}")
        var now = Instant.parse("2026-01-01T09:00:00Z")
        try {
            first.join(listOf(PresenceConnection(room, ConnectionId.of(UUID.randomUUID()), PresenceMember.of("alex"))), now + Duration.ofSeconds(30))
            first.sweep(now)
            now += Duration.ofSeconds(40)

            assertThat(second.sweep(now), equalTo(emptySet()))
            Thread.sleep(WINDOW.toMillis())
            assertThat(second.sweep(now), equalTo(setOf(room)))
        } finally {
            listOf(first, second).forEach { it.close() }
        }
    }

    @Test
    fun `closing a backend leaves a client it was given open for others`() {
        val client = RedisClient.create(redisUrl)
        try {
            RedisPresenceBackend(client).apply { start() }.close()

            assertThat(client.connect().use { it.sync().ping() }, equalTo("PONG"))
        } finally {
            client.shutdown()
        }
    }

    @Test
    fun `a stalled Redis fails presence calls within a second, so a redraw holding a permit gives it back`() {
        val topic = Topic.of("stalled-${UUID.randomUUID()}")
        val connection = PresenceConnection(topic, ConnectionId.of(UUID.randomUUID()), PresenceMember.of("alex"))
        val stalled = backend().apply { start() }
        val pauser = RedisClient.create(redisUrl)
        try {
            val paused = System.nanoTime()
            pauser.connect().use { it.sync().clientPause(PAUSE.toMillis()) }

            val took = listOf<() -> Unit>({ stalled.present(setOf(topic), Instant.now()) }, { stalled.join(listOf(connection), Instant.now() + Duration.ofSeconds(30)) }, { stalled.set(topic, connection.member, "x", Instant.now()) })
                .map { call -> System.nanoTime().also { runCatching(call) }.let { Duration.ofNanos(System.nanoTime() - it) } }

            assertThat(took.filter { it >= Duration.ofMillis(1500) }, equalTo(emptyList()))
            Thread.sleep(maxOf(0, PAUSE.toMillis() - Duration.ofNanos(System.nanoTime() - paused).toMillis()))
        } finally {
            pauser.shutdown()
            stalled.close()
        }
    }
}

private val PAUSE = Duration.ofSeconds(3)

private val WINDOW = Duration.ofMillis(500)
