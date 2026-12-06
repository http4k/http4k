package org.http4k.fanbelt.presence

import org.http4k.fanbelt.bus.Topic
import org.http4k.fanbelt.infrastructure.Lifecycle
import org.http4k.fanbelt.store.TableName
import java.time.Instant

data class PresenceConnection(val topic: Topic, val id: ConnectionId, val member: PresenceMember)

/**
 * Where presence is kept, shared by every node.
 */
interface PresenceBackend : Lifecycle {
    fun join(connections: List<PresenceConnection>, expiresAt: Instant)
    fun leave(connection: PresenceConnection, now: Instant)
    fun set(topic: Topic, member: PresenceMember, value: String, now: Instant): Boolean
    fun present(topic: Topic, now: Instant): Map<PresenceMember, String?>
    fun present(topics: Set<Topic>, now: Instant): Map<Topic, Map<PresenceMember, String?>> = topics.associateWith { present(it, now) }
    fun sweep(now: Instant): Set<Topic>

    companion object {
        val TABLE = TableName.of("fanbelt_presence")
    }
}
