package org.http4k.fanbelt.state

import dev.forkhandles.values.Value
import dev.forkhandles.values.ValueFactory
import dev.forkhandles.values.parseOrNull
import org.http4k.fanbelt.bus.Subscription
import org.http4k.fanbelt.presence.PresenceMember
import org.http4k.fanbelt.tenancy.Scope

/**
 * Who's present, with the value each carries.
 */
class PresenceState<Key : Any, Member : Value<Primitive>, Primitive : Any, Carried : Value<*>> internal constructor(
    override val name: StateName,
    private val show: (Key) -> String,
    private val members: ValueFactory<Member, Primitive>,
    private val carrying: ValueFactory<Carried, *>?,
) : State<Key, Map<Member, Carried?>>() {

    override fun read(tracker: Tracker, key: Key): Map<Member, Carried?> {
        val topic = topic(key)
        tracker.watch(topic)
        return tracker.present(topic).entries.mapNotNull { (member, carried) ->
            members.parseOrNull(member.value)?.to(carried?.let { carrying?.parse(it) })
        }.toMap()
    }

    internal fun join(scope: Scope, actor: Member, key: Key): Subscription =
        scope.presence.join(topic(key), member(actor))

    internal fun carry(scope: Scope, actor: Member, key: Key, value: Carried) =
        scope.presence.set(topic(key), member(actor), checkNotNull(carrying).show(value))

    private fun topic(key: Key) = topic(name, show(key))

    private fun member(actor: Member) = PresenceMember.of(members.show(actor))
}
