package org.http4k.fanbelt.presence.memory

import org.http4k.fanbelt.bus.Topic
import org.http4k.fanbelt.presence.ConnectionId
import org.http4k.fanbelt.presence.PresenceBackend
import org.http4k.fanbelt.presence.PresenceConnection
import org.http4k.fanbelt.presence.PresenceMember
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap

/**
 * Presence in memory, for one node.
 */
class InMemoryPresenceBackend : PresenceBackend {
    private data class Entry(val member: PresenceMember, val expiresAt: Instant)

    private val topics = ConcurrentHashMap<Topic, ConcurrentHashMap<ConnectionId, Entry>>()
    private val values = ConcurrentHashMap<Topic, ConcurrentHashMap<PresenceMember, String>>()

    override fun join(connections: List<PresenceConnection>, expiresAt: Instant) {
        connections.forEach { connection -> topics.compute(connection.topic) { _, entries -> (entries ?: ConcurrentHashMap()).also { it[connection.id] = Entry(connection.member, expiresAt) } } }
    }

    override fun leave(connection: PresenceConnection, now: Instant) {
        topics.computeIfPresent(connection.topic) { _, entries -> entries.also { it.remove(connection.id) }.takeIf { it.isNotEmpty() } }
        forget(connection.topic, now)
    }

    override fun set(topic: Topic, member: PresenceMember, value: String, now: Instant) =
        (member in live(topic, now)).also { here ->
            if (here) values.compute(topic) { _, carried -> (carried ?: ConcurrentHashMap()).also { it[member] = value } }
        }

    override fun present(topic: Topic, now: Instant): Map<PresenceMember, String?> {
        val carried = values[topic].orEmpty()
        return live(topic, now).associateWith(carried::get)
    }

    override fun sweep(now: Instant): Set<Topic> {
        val swept = topics.filter { (_, entries) -> entries.values.removeIf { it.expiresAt <= now } }.keys.toSet()
        swept.forEach { topic ->
            topics.computeIfPresent(topic) { _, entries -> entries.takeIf { it.isNotEmpty() } }
            forget(topic, now)
        }
        return swept
    }

    private fun live(topic: Topic, now: Instant) = topics[topic].orEmpty().values.filter { it.expiresAt > now }.map { it.member }.toSet()

    private fun forget(topic: Topic, now: Instant) {
        values.computeIfPresent(topic) { _, carried -> carried.also { it.keys.retainAll(live(topic, now)) }.takeIf { it.isNotEmpty() } }
    }
}
