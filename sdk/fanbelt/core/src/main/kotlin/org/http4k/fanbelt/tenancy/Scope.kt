package org.http4k.fanbelt.tenancy

import dev.forkhandles.values.Value
import io.opentelemetry.api.trace.Span
import org.http4k.events.Events
import org.http4k.fanbelt.bus.Bus
import org.http4k.fanbelt.bus.Subscription
import org.http4k.fanbelt.bus.Topic
import org.http4k.fanbelt.events.Executed
import org.http4k.fanbelt.events.Published
import org.http4k.fanbelt.events.eventTenant
import org.http4k.fanbelt.feature.Access
import org.http4k.fanbelt.feature.Allowed
import org.http4k.fanbelt.feature.Changes
import org.http4k.fanbelt.feature.Denied
import org.http4k.fanbelt.feature.Hidden
import org.http4k.fanbelt.feature.Operation
import org.http4k.fanbelt.feature.OperationRefused
import org.http4k.fanbelt.feature.Outcome
import org.http4k.fanbelt.feature.Refusal
import org.http4k.fanbelt.feature.Refused
import org.http4k.fanbelt.feature.Rejected
import org.http4k.fanbelt.feature.Visit
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.infrastructure.childSpan
import org.http4k.fanbelt.job.JobTables
import org.http4k.fanbelt.job.JobTrace
import org.http4k.fanbelt.presence.Presence
import org.http4k.fanbelt.presence.PresenceMember
import org.http4k.fanbelt.state.PresenceState
import org.http4k.fanbelt.state.PresenceView
import org.http4k.fanbelt.state.Reads
import org.http4k.fanbelt.state.State
import org.http4k.fanbelt.state.Tracker
import org.http4k.fanbelt.state.snapshot
import org.http4k.fanbelt.store.DocumentStorage
import org.http4k.fanbelt.store.LockKey
import org.http4k.fanbelt.store.Tables
import org.http4k.fanbelt.store.TenantNotFound
import java.time.Duration
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit.NANOSECONDS

/**
 * Anything that acts in a tenant: the key-less and input-less forms are written once, here.
 */
abstract class Acts : Reads() {
    /**
     * Joins a presence under the key.
     */
    abstract fun <Key : Any, Member : Value<Primitive>, Primitive : Any> join(presence: PresenceState<Key, Member, Primitive, *>, actor: Member, key: Key): Subscription

    /**
     * Joins a presence with no key.
     */
    fun <Member : Value<Primitive>, Primitive : Any> join(presence: PresenceState<Unit, Member, Primitive, *>, actor: Member): Subscription = join(presence, actor, Unit)

    /**
     * Carries a value in a presence under the key.
     */
    abstract fun <Key : Any, Member : Value<Primitive>, Primitive : Any, Carried : Value<*>> carry(presence: PresenceState<Key, Member, Primitive, Carried>, actor: Member, key: Key, value: Carried)

    /**
     * Carries a value in a presence with no key.
     */
    fun <Member : Value<Primitive>, Primitive : Any, Carried : Value<*>> carry(presence: PresenceState<Unit, Member, Primitive, Carried>, actor: Member, value: Carried) = carry(presence, actor, Unit, value)

    /**
     * Opens a visit with an input.
     */
    abstract fun <Actor, Input> open(visit: Visit<Actor, Input>, actor: Actor, input: Input): Subscription

    /**
     * Opens a visit with no input.
     */
    fun <Actor> open(visit: Visit<Actor, Unit>, actor: Actor): Subscription = open(visit, actor, Unit)
}

/**
 * One tenant: runs its operations, reads its states and joins its presences.
 */
class Scope internal constructor(
    val tenant: TenantId,
    private val storage: DocumentStorage,
    shared: Bus,
    presence: Presence,
    private val redrawing: Semaphore,
    internal val runtime: AppRuntime,
) : Acts() {
    internal val events: Events = { runtime.events(eventTenant(tenant, it)) }

    val bus: Bus = TenantBus(shared, tenant, events)

    /**
     * Runs an operation as the actor.
     */
    fun <Actor, Input, Result : Any> execute(operation: Operation<Actor, Input, Result>, actor: Actor, input: Input): Outcome<Result> =
        runtime.childSpan("operation ${operation.name}", "fanbelt.tenant" to tenant.value, "fanbelt.operation" to operation.name.value) { span ->
            decide(operation, actor, input).also { span.setAttribute("fanbelt.outcome", it.traceName) }
        }

    private fun <Actor, Input, Result : Any> decide(operation: Operation<Actor, Input, Result>, actor: Actor, input: Input): Outcome<Result> {
        val outcome = try {
            storage.write { tenants ->
                val tables = tenants.tenantTables(tenant, operation.key(input)?.let { LockKey.of(it.toString()) })
                when (val decided = operation.decide(Tracker(tenant, tables, PresenceView.Hidden, runtime.clock.instant()), actor, input)) {
                    is Changes -> decided.also { JobTables(tenants.globalTables().jobs()).record(tenant, it.topics, JobTrace.current()) }
                    is Rejected -> throw Refused(decided)
                    Denied -> throw Refused(Denied)
                    Hidden -> throw Refused(Hidden)
                }
            }
        } catch (refused: Refused) {
            val rule = refused.rule
            if (rule != null && refused.outcome is Refusal) events(OperationRefused(operation.name, actor, refused.key, rule, refused.outcome))
            refused.outcome
        } catch (_: TenantNotFound) {
            Hidden
        }
        events(Executed(operation.name, actor, operation.key(input), outcome))
        if (outcome is Changes) bus.publish(outcome.topics)
        return outcome
    }

    override fun <Key : Any, Model> read(state: State<Key, Model>, key: Key): Model = snapshot(emptySet(), state.name) { ctx ->
        ctx.read(state, key).also { found -> if (found is Access<*>) Span.current().setAttribute("fanbelt.access", found.traceName) }
    }.value

    /**
     * Runs an operation with no actor.
     */
    fun <Input, Result : Any> execute(operation: Operation<Unit, Input, Result>, input: Input): Outcome<Result> = execute(operation, Unit, input)

    override fun <Key : Any, Member : Value<Primitive>, Primitive : Any> join(presence: PresenceState<Key, Member, Primitive, *>, actor: Member, key: Key): Subscription =
        presence.join(this, actor, key)

    override fun <Key : Any, Member : Value<Primitive>, Primitive : Any, Carried : Value<*>> carry(presence: PresenceState<Key, Member, Primitive, Carried>, actor: Member, key: Key, value: Carried) {
        presence.carry(this, actor, key, value)
    }

    override fun <Actor, Input> open(visit: Visit<Actor, Input>, actor: Actor, input: Input): Subscription = visit.open(this, actor, input)

    internal val presence: Presence = TenantPresence(presence, tenant)

    internal fun <R> redraw(waited: (Duration) -> Unit, block: () -> R): R {
        if (!redrawing.tryAcquire(0, NANOSECONDS)) {
            val started = System.nanoTime()
            redrawing.acquire()
            waited(Duration.ofNanos(System.nanoTime() - started))
        }
        try {
            return block()
        } finally {
            redrawing.release()
        }
    }

    internal fun <R> tables(block: (Tables) -> R): R = storage.read { block(it.tenantTables(tenant)) }
}

private class TenantBus(private val shared: Bus, private val tenant: TenantId, private val events: Events) : Bus {
    override fun publish(topics: Set<Topic>) {
        topics.forEach { events(Published(it)) }
        shared.publish(topics.map(tenant::invoke).toSet())
    }

    override fun subscribe(topics: Set<Topic>, onChange: () -> Unit) =
        shared.subscribe(topics.map(tenant::invoke).toSet(), onChange)
}

private class TenantPresence(private val shared: Presence, private val tenant: TenantId) : Presence {
    override fun present(topics: Set<Topic>): Map<Topic, Map<PresenceMember, String?>> {
        val present = shared.present(topics.map(tenant::invoke).toSet())
        return topics.associateWith { topic -> present.getValue(tenant(topic)) }
    }

    override fun set(topic: Topic, member: PresenceMember, value: String) = shared.set(tenant(topic), member, value)

    override fun join(topic: Topic, member: PresenceMember) = shared.join(tenant(topic), member)
}

private val Outcome<*>.traceName
    get() = when (this) {
        is Changes -> "changes"
        is Rejected -> "rejected"
        Denied -> "denied"
        Hidden -> "hidden"
    }

private val Access<*>.traceName
    get() = when (this) {
        is Allowed -> "allowed"
        is Rejected -> "rejected"
        Denied -> "denied"
        Hidden -> "hidden"
    }
