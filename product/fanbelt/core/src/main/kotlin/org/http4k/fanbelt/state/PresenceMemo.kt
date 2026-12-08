package org.http4k.fanbelt.state

import org.http4k.fanbelt.bus.Topic
import org.http4k.fanbelt.presence.Presence
import org.http4k.fanbelt.presence.PresenceMember

/**
 * Who is present, as one read or operation sees it.
 */
internal fun interface PresenceView {
    fun present(topic: Topic): Map<PresenceMember, String?>

    companion object {
        /**
         * An operation's view: it can't see presence.
         */
        val Hidden = PresenceView { error("$it is presence, which an operation can't see") }
    }
}

/**
 * Who is present, for one read: the prefetch is fetched together first, any other topic the first time the read asks for it, then kept.
 */
internal class PresenceMemo(private val presence: Presence, prefetch: Set<Topic>) : PresenceView {
    private val fetched = (if (prefetch.isEmpty()) emptyMap() else presence.present(prefetch)).toMutableMap()

    override fun present(topic: Topic): Map<PresenceMember, String?> = fetched.getOrPut(topic) { presence.present(setOf(topic)).getValue(topic) }
}
