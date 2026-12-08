package org.http4k.fanbelt.state

import dev.forkhandles.values.Value
import dev.forkhandles.values.ValueFactory
import dev.forkhandles.values.parseOrNull
import io.opentelemetry.api.trace.Span
import org.http4k.fanbelt.bus.Subscription
import org.http4k.fanbelt.infrastructure.childSpan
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

    internal fun join(scope: Scope, actor: Member, key: Key): Subscription = traced(scope, "join") {
        scope.presence.join(topic(key), member(actor))
    }

    internal fun carry(scope: Scope, actor: Member, key: Key, value: Carried) = traced(scope, "carry") { span ->
        scope.presence.set(topic(key), member(actor), checkNotNull(carrying).show(value)).also { span.setAttribute("fanbelt.present", it) }
    }

    private fun <T> traced(scope: Scope, verb: String, block: (Span) -> T) =
        scope.runtime.childSpan("presence $verb $name", "fanbelt.tenant" to scope.tenant.value, "fanbelt.presence" to name.value, block = block)

    private fun topic(key: Key) = topic(name, show(key))

    private fun member(actor: Member) = PresenceMember.of(members.show(actor))
}
