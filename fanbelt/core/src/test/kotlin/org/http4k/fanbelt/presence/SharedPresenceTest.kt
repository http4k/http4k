package org.http4k.fanbelt.presence

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import com.natpryce.hamkrest.has
import com.natpryce.hamkrest.throws
import dev.forkhandles.time.DeterministicScheduler
import org.http4k.config.Environment
import org.http4k.events.Event
import org.http4k.fanbelt.bus.Topic
import org.http4k.fanbelt.bus.memory.InMemoryBus
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset.UTC
import java.util.Random
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

class SharedPresenceTest {
    private val scheduler = DeterministicScheduler(Instant.EPOCH)
    private val events = CopyOnWriteArrayList<Event>()
    private val good = Topic.of("good")
    private val other = Topic.of("other")
    private val failing = AtomicBoolean(false)
    private val renewals = CopyOnWriteArrayList<List<PresenceConnection>>()
    private val sweeps = AtomicInteger()

    private val backend = object : PresenceBackend {
        override fun join(connections: List<PresenceConnection>, expiresAt: Instant) {
            if (failing.get()) error("can't renew")
            renewals += connections
        }

        override fun leave(connection: PresenceConnection, now: Instant) {}
        override fun set(topic: Topic, member: PresenceMember, value: String, now: Instant) = true
        override fun present(topic: Topic, now: Instant) = emptyMap<PresenceMember, String?>()
        override fun sweep(now: Instant): Set<Topic> = emptySet<Topic>().also { sweeps.incrementAndGet() }
    }

    private val heartbeat = Duration.ofSeconds(10)

    private val bus = InMemoryBus(scheduler) {}

    private fun started() = SharedPresence(backend, bus, scheduler, Clock.fixed(Instant.EPOCH, UTC), Random(0), { events += it }, ttl = Duration.ofSeconds(30), heartbeat = heartbeat).apply { start() }

    private fun beats(count: Int) = repeat(count) { scheduler.tick(heartbeat) }

    @Test
    fun `every heartbeat renews all of a node's connections in one call`() {
        val presence = started()
        presence.join(good, PresenceMember.of("alex"))
        presence.join(good, PresenceMember.of("sam"))
        presence.join(other, PresenceMember.of("alex"))

        beats(1)

        assertThat(renewals.map { it.size }, equalTo(listOf(1, 1, 1, 3)))
    }

    @Test
    fun `a renewal failing is reported without stopping the sweep, and renewing again is reported once`() {
        val presence = started()
        presence.join(good, PresenceMember.of("alex"))
        failing.set(true)

        beats(3)
        assertThat(sweeps.get(), equalTo(3))
        assertThat(events.filterIsInstance<PresenceRenewalFailed>().size, equalTo(3))

        failing.set(false)
        beats(2)
        assertThat(events.filterIsInstance<PresenceRecovered>().size, equalTo(1))
    }

    @Test
    fun `renewing again republishes every topic the node rejoined, so other nodes see its members return`() {
        val presence = started()
        presence.join(good, PresenceMember.of("alex"))
        presence.join(other, PresenceMember.of("sam"))
        val heard = CopyOnWriteArrayList<Topic>()
        bus.subscribe(setOf(good)) { heard += good }
        bus.subscribe(setOf(other)) { heard += other }
        failing.set(true)
        beats(4)
        assertThat(heard.toSet(), equalTo(emptySet()))

        failing.set(false)
        beats(1)

        assertThat(heard.toSet(), equalTo(setOf(good, other)))
    }

    @Test
    fun `a lease no longer than two heartbeats is refused, since its members would flicker out between renewals`() {
        val env = Environment.from("FANBELT_PRESENCE_TTL" to "PT20S", "FANBELT_PRESENCE_HEARTBEAT" to "PT10S")

        assertThat(
            { AppInfra(AppRuntime(scheduler = scheduler), env = env) },
            throws<IllegalArgumentException>(has(Throwable::message, equalTo("FANBELT_PRESENCE_TTL (PT20S) must be more than twice FANBELT_PRESENCE_HEARTBEAT (PT10S), or members drop out between renewals")))
        )
    }

    @Test
    fun `a join the backend refuses is reported and left to the next renewal, which joins it and says so`() {
        val presence = started()
        val heard = CopyOnWriteArrayList<Topic>()
        bus.subscribe(setOf(good)) { heard += good }
        failing.set(true)
        presence.join(good, PresenceMember.of("alex"))
        scheduler.runUntilIdle()
        heard.clear()

        failing.set(false)
        beats(1)

        assertThat(
            Triple(renewals.map { c -> c.map { it.member } }, heard.toList(), events.map { it::class }),
            equalTo(Triple(listOf(listOf(PresenceMember.of("alex"))), listOf(good), listOf(PresenceJoinFailed::class, PresenceRecovered::class)))
        )
    }

    @Test
    fun `joining presence that was never started fails, naming the fix`() {
        val presence = SharedPresence(backend, InMemoryBus(scheduler) {}, scheduler, Clock.fixed(Instant.EPOCH, UTC), Random(0), { events += it }, Duration.ofSeconds(30), Duration.ofSeconds(10))

        assertThat({ presence.join(good, PresenceMember.of("alex")) }, throws<IllegalStateException>(has(Throwable::message, equalTo("SharedPresence isn't started: add it to the App's Node"))))
    }
}
