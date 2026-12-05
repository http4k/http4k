package org.http4k.fanbelt.state

import org.http4k.fanbelt.bus.Topic
import org.http4k.fanbelt.feature.Access
import org.http4k.fanbelt.feature.ActorKey
import org.http4k.fanbelt.feature.Rule
import org.http4k.fanbelt.presence.PresenceMember
import org.http4k.fanbelt.store.Tables
import org.http4k.fanbelt.tenancy.Scope
import org.http4k.fanbelt.tenancy.TenantId
import java.time.Instant

/**
 * Anything that reads states: the key-less and rule forms are written once, here.
 */
abstract class Reads {
    /**
     * Reads a state under the key.
     */
    abstract fun <Key : Any, Model> read(state: State<Key, Model>, key: Key): Model

    /**
     * Reads a state with no key.
     */
    fun <Model> read(state: State<Unit, Model>): Model = read(state, Unit)

    /**
     * Reads a rule for an actor and a key.
     */
    fun <Actor : Any, Key : Any, Found> read(rule: Rule<Actor, Key, Found>, actor: Actor, key: Key): Access<Found> = read(rule, ActorKey(actor, key))

    /**
     * Reads a rule with no key, for an actor.
     */
    @JvmName("readForUnitRule")
    fun <Actor : Any, Found> read(rule: Rule<Actor, Unit, Found>, actor: Actor): Access<Found> = read(rule, actor, Unit)
}

/**
 * What derived states and rules read through.
 */
class StateContext<Domain> internal constructor(internal val tracker: Tracker, val domain: Domain) : Reads() {
    val tenant: TenantId get() = tracker.tenant

    fun watch(vararg topics: Topic) = tracker.watch(*topics)

    override fun <Key : Any, Model> read(state: State<Key, Model>, key: Key): Model = state.read(tracker, key)

    fun stale(at: Instant) = tracker.stale(at)
}

internal class Tracker(
    internal val tenant: TenantId,
    internal val tables: Tables,
    private val known: Map<Topic, Map<PresenceMember, String?>>?,
    private val now: Instant,
) {
    private val watched = mutableSetOf<Topic>()
    private val presenceRead = mutableSetOf<Topic>()

    internal val topics: Set<Topic> get() = watched.toSet()

    internal val presence: Set<Topic> get() = presenceRead.toSet()

    internal var staleAt: Instant? = null
        private set

    fun watch(vararg topics: Topic) {
        watched += topics
    }

    fun stale(at: Instant) {
        if (at > now) staleAt = staleAt?.let { minOf(it, at) } ?: at
    }

    internal fun present(topic: Topic): Map<PresenceMember, String?> {
        checkNotNull(known) { "$topic is presence, which an operation can't see" }
        presenceRead += topic
        return known[topic].orEmpty()
    }
}

fun <R> Scope.reading(block: (StateContext<Unit>) -> R): Snapshot<R> = snapshot(emptySet(), block)
