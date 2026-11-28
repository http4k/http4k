package org.http4k.fanbelt.presence.exposed

import org.http4k.fanbelt.bus.Topic
import org.http4k.fanbelt.presence.PresenceBackend
import org.http4k.fanbelt.presence.PresenceConnection
import org.http4k.fanbelt.presence.PresenceMember
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.core.max
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.batchUpsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import java.sql.Connection
import java.time.Instant

/**
 * Presence in a SQL table through Exposed, shared by every node.
 */
class ExposedPresenceBackend(
    private val db: Database,
    private val presence: PresenceTable = PresenceTable(),
) : PresenceBackend {

    override fun join(connections: List<PresenceConnection>, expiresAt: Instant) {
        if (connections.isEmpty()) return
        val ordered = connections.sortedWith(compareBy({ it.topic.value }, { it.id.toString() }))
        transaction(db) {
            presence.batchUpsert(ordered) { connection ->
                this[presence.key] = connection.topic.value
                this[presence.connection] = connection.id.toString()
                this[presence.who] = connection.member.value
                this[presence.expiresAt] = expiresAt.toEpochMilli()
            }
            val table = identity(presence)
            val key = identity(presence.key)
            val who = identity(presence.who)
            val value = identity(presence.value)
            val own = identity(presence.connection)
            val jdbc = connection.connection
            check(jdbc is Connection) { "Expected a JDBC connection but got $jdbc" }
            jdbc.prepareStatement(
                "UPDATE $table SET $value = (SELECT MAX(s.$value) FROM $table s WHERE s.$key = $table.$key AND s.$who = $table.$who) " +
                    "WHERE $value IS NULL AND $own IN (${ordered.joinToString { "?" }})",
            ).use {
                ordered.forEachIndexed { index, connection -> it.setString(index + 1, connection.id.toString()) }
                it.executeUpdate()
            }
        }
    }

    override fun leave(connection: PresenceConnection, now: Instant) {
        transaction(db) { presence.deleteWhere { (presence.key eq connection.topic.value) and (presence.connection eq connection.id.toString()) } }
    }

    override fun set(topic: Topic, member: PresenceMember, value: String, now: Instant) {
        transaction(db) { presence.update({ live(topic, now) and (presence.who eq member.value) }) { it[presence.value] = value } }
    }

    override fun present(topic: Topic, now: Instant) = present(setOf(topic), now).getValue(topic)

    override fun present(topics: Set<Topic>, now: Instant) = transaction(db) {
        val carried = presence.value.max()
        val found = presence.select(presence.key, presence.who, carried)
            .where { (presence.key inList topics.map(Topic::value)) and unexpired(now) }
            .groupBy(presence.key, presence.who)
            .groupBy({ Topic.of(it[presence.key]) }, { PresenceMember.of(it[presence.who]) to it[carried] })
        topics.associateWith { found[it].orEmpty().toMap() }
    }

    override fun sweep(now: Instant) = transaction(db) {
        val millis = now.toEpochMilli()
        presence.select(presence.key).where { presence.expiresAt lessEq millis }.map { Topic.of(it[presence.key]) }.toSet()
            .also { presence.deleteWhere { presence.expiresAt lessEq millis } }
    }

    private fun live(topic: Topic, now: Instant) = (presence.key eq topic.value) and unexpired(now)

    private fun unexpired(now: Instant) = presence.expiresAt greater now.toEpochMilli()
}
