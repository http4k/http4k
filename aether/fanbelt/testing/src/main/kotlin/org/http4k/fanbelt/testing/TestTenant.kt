package org.http4k.fanbelt.testing

import dev.forkhandles.values.Value
import org.http4k.config.Environment.Companion.EMPTY
import org.http4k.fanbelt.bus.Subscription
import org.http4k.fanbelt.feature.Changes
import org.http4k.fanbelt.feature.Operation
import org.http4k.fanbelt.feature.Outcome
import org.http4k.fanbelt.feature.Visit
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.job.Job
import org.http4k.fanbelt.job.Jobs
import org.http4k.fanbelt.state.PresenceState
import org.http4k.fanbelt.state.Snapshot
import org.http4k.fanbelt.state.State
import org.http4k.fanbelt.state.StateContext
import org.http4k.fanbelt.state.reading
import org.http4k.fanbelt.store.DocumentStorage
import org.http4k.fanbelt.store.Tables
import org.http4k.fanbelt.store.memory.InMemoryDocumentStorage
import org.http4k.fanbelt.tenancy.Acts
import org.http4k.fanbelt.tenancy.Creating
import org.http4k.fanbelt.tenancy.Deleting
import org.http4k.fanbelt.tenancy.Tenant
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.fanbelt.testing.infrastructure.TestRuntime
import org.http4k.fanbelt.testing.infrastructure.TestScheduler
import java.time.Duration

/**
 * Drives features for one tenant in a test, without HTTP, attached to the infra an app runs on.
 */
class TestTenant(private val infra: AppInfra, tenant: TenantId = ACME) : Acts() {
    private val scope = infra.scope(tenant)

    val runtime = infra.runtime
    private val scheduler = runtime.scheduler as? TestScheduler ?: error("A TestTenant runs its app's scheduler, so the app needs a TestScheduler")

    private val watches = mutableMapOf<Pair<State<*, *>, Any>, Watch>()

    fun runs(vararg jobs: Job<*>) = Jobs(infra, *jobs).start()

    /**
     * Runs an operation as the actor.
     */
    fun <Actor, Input, Result : Any> execute(operation: Operation<Actor, Input, Result>, actor: Actor, input: Input): Verdict =
        run(operation, actor, input).asVerdict()

    /**
     * Runs an operation with no actor.
     */
    fun <Input, Result : Any> execute(operation: Operation<Unit, Input, Result>, input: Input) = execute(operation, Unit, input)

    /**
     * Creates the tenant with the app's creation, as the actor.
     */
    fun <Actor, Input> create(creation: Creating<Actor, Input>, actor: Actor, input: Input): Verdict =
        creating(creation, actor, input).asVerdict()

    /**
     * Creates the tenant with a creation that has no actor.
     */
    fun <Input> create(creation: Creating<Unit, Input>, input: Input) = create(creation, Unit, input)

    /**
     * Creates the tenant with a creation that has no actor or input.
     */
    fun create(creation: Creating<Unit, Unit>) = create(creation, Unit, Unit)

    /**
     * Creates the tenant with the app's creation, as the actor, as setup.
     */
    fun <Actor, Input> given(creation: Creating<Actor, Input>, actor: Actor, input: Input): Tenant =
        creating(creation, actor, input).accepted()

    /**
     * Creates the tenant with a creation that has no actor, as setup.
     */
    fun <Input> given(creation: Creating<Unit, Input>, input: Input) = given(creation, Unit, input)

    /**
     * Creates the tenant with a creation that has no actor or input, as setup.
     */
    fun given(creation: Creating<Unit, Unit>) = given(creation, Unit, Unit)

    /**
     * Deletes the tenant with the app's deletion, as the actor.
     */
    fun <Actor> delete(deletion: Deleting<Actor>, actor: Actor): Verdict =
        deletion(infra, scope.tenant, actor).also { settle() }.asVerdict()

    /**
     * Deletes the tenant with a deletion that has no actor.
     */
    fun delete(deletion: Deleting<Unit>) = delete(deletion, Unit)

    /**
     * Runs an operation as the actor, as setup.
     */
    fun <Actor, Input, Result : Any> given(operation: Operation<Actor, Input, Result>, actor: Actor, input: Input): Result =
        run(operation, actor, input).accepted()

    /**
     * Runs an operation with no actor, as setup.
     */
    fun <Input, Result : Any> given(operation: Operation<Unit, Input, Result>, input: Input) = given(operation, Unit, input)

    @Suppress("UNCHECKED_CAST")
    override fun <Key : Any, Model> read(state: State<Key, Model>, key: Key): Model {
        settle()
        val read = state to key
        return observe(read, watches.getOrPut(read) { Watch { ctx -> ctx.read(state, key) } }) as Model
    }

    override fun <Key : Any, Member : Value<Primitive>, Primitive : Any> join(presence: PresenceState<Key, Member, Primitive, *>, actor: Member, key: Key): Subscription =
        settling(scope.join(presence, actor, key))

    override fun <Actor, Input> open(visit: Visit<Actor, Input>, actor: Actor, input: Input): Subscription = settling(scope.open(visit, actor, input))

    override fun <Key : Any, Member : Value<Primitive>, Primitive : Any, Carried : Value<*>> carry(presence: PresenceState<Key, Member, Primitive, Carried>, actor: Member, key: Key, value: Carried) {
        scope.carry(presence, actor, key, value)
        settle()
    }

    private fun settling(opened: Subscription): Subscription {
        settle()
        return Subscription {
            opened.close()
            settle()
        }
    }

    fun <R> tables(block: (Tables) -> R): R = infra.storage.read { block(it.tablesFor(scope.tenant)) }

    fun settle() {
        scheduler.runUntilIdle()
        watches.toList().forEach { (read, watch) -> observe(read, watch) }
    }

    fun tick(by: Duration) {
        scheduler.tick(by)
        settle()
    }

    private fun <Actor, Input> creating(creation: Creating<Actor, Input>, actor: Actor, input: Input) =
        creation(infra, scope.tenant, actor, input).also { settle() }

    private fun <Actor, Input, Result : Any> run(operation: Operation<Actor, Input, Result>, actor: Actor, input: Input) =
        scope.execute(operation, actor, input).also { settle() }

    private fun observe(read: Pair<State<*, *>, Any>, watch: Watch): Any? {
        val snapshot = scope.reading(watch.reread)
        val before = watch.last
        val wentStale = before?.staleAt?.let { runtime.clock.instant() >= it } ?: false
        val published = watch.published.also { watch.published = false }
        val listened = watch.listening
        watch.last = snapshot
        watch.listening = scope.bus.subscribe(snapshot.topics) { watch.published = true }
        listened?.close()
        if (before != null) {
            check(before.value == snapshot.value || published || wentStale) {
                "${read.first.name}(${read.second}) changed without being published:\n  before ${before.value}\n  after  ${snapshot.value}"
            }
        }
        return snapshot.value
    }
}

/**
 * A read the test tenant keeps checking: what it last saw, and whether a topic it reads was published since.
 */
private class Watch(val reread: (StateContext<Unit>) -> Any?) {
    var last: Snapshot<Any?>? = null
    var listening: Subscription? = null

    @Volatile
    var published = false
}

/**
 * A test tenant, `acme`, on an app of its own. It doesn't exist until a step creates it, as `given(PlainTenancy.create)` or with the app's creation.
 */
fun TestTenant(runtime: TestRuntime = TestRuntime(), storage: (AppRuntime) -> DocumentStorage = { InMemoryDocumentStorage() }) =
    TestTenant(AppInfra(runtime, env = EMPTY, storage = storage).apply { start() })

private val ACME = TenantId.of("acme")

private fun <Result> Outcome<Result>.accepted(): Result = when (this) {
    is Changes -> result
    else -> error("expected the operation to be accepted, but it was $this")
}
