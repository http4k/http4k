package org.http4k.fanbelt.tenancy

import org.http4k.fanbelt.events.reported
import org.http4k.fanbelt.feature.Access
import org.http4k.fanbelt.feature.ActorKey
import org.http4k.fanbelt.feature.Allowed
import org.http4k.fanbelt.feature.Changes
import org.http4k.fanbelt.feature.Denied
import org.http4k.fanbelt.feature.Feature
import org.http4k.fanbelt.feature.Hidden
import org.http4k.fanbelt.feature.Operation
import org.http4k.fanbelt.feature.OperationName
import org.http4k.fanbelt.feature.Outcome
import org.http4k.fanbelt.feature.Rejected
import org.http4k.fanbelt.feature.Rule
import org.http4k.fanbelt.feature.declared
import org.http4k.fanbelt.feature.found
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.input.FieldName
import org.http4k.fanbelt.state.Tracker
import org.http4k.fanbelt.state.topic
import org.http4k.fanbelt.store.Directory
import org.http4k.fanbelt.store.Identified
import org.http4k.fanbelt.store.Table
import org.http4k.fanbelt.store.TableName
import org.http4k.fanbelt.store.Tables
import org.http4k.fanbelt.store.Tenants
import org.http4k.fanbelt.store.first
import kotlin.reflect.KClass

/**
 * Which tenants exist, and how one is created and deleted. Its creations and deletions run in the tenant over the domain, as a feature's operations do, and Fanbelt keeps the tenant's row around them.
 */
abstract class Tenancy<Domain, Actor : Any>(internal val infra: AppInfra, private val domain: (Tables) -> Domain) {
    /**
     * A tenancy over the feature's domain, so its creations and deletions share the feature's rules.
     */
    constructor(infra: AppInfra, feature: Feature<Domain, Actor>) : this(infra, feature.domain)

    /**
     * Reads the tenants, across every tenant.
     */
    fun <R> read(block: (Directory<Tenant>) -> R): R = read(Tenants.TABLE, Tenant::class, block)

    /**
     * Reads one of the app's tables keyed by tenant, across every tenant.
     */
    fun <T : Identified<TenantId>, R> read(name: TableName, type: KClass<T>, block: (Directory<T>) -> R): R =
        infra.storage.read { tenants -> tenants.globalTables().let { global -> block(Directory(global(name, type) { it }, global)) } }

    internal fun exists(tenant: TenantId) = infra.storage.read { it.globalTables().tenants().get(tenant) } != null

    /**
     * A creation with no rule.
     */
    protected fun <Input> creating(decide: (Domain, Actor, Input) -> Outcome<*>) =
        creating<Input, Unit>({ null }, { _, _, _ -> }) { domain, actor, input, _ -> decide(domain, actor, input) }

    /**
     * A creation guarded by a rule on a key taken from its input.
     */
    protected fun <Input, Key : Any, Found> creating(
        rule: Rule<Actor, Key, Found>,
        key: (Input) -> Key,
        decide: (Domain, Actor, Input, Found) -> Outcome<*>,
    ) = creating({ input -> key(input).reported() }, { tracker, actor, input -> rule.found(tracker, ActorKey(actor, key(input))) }, decide)

    /**
     * A creation guarded by a rule keyed on the whole input.
     */
    protected fun <Input : Any, Found> creating(
        rule: Rule<Actor, Input, Found>,
        decide: (Domain, Actor, Input, Found) -> Outcome<*>,
    ) = creating(rule, { it }, decide)

    /**
     * A creation guarded by a rule on the actor alone.
     */
    @JvmName("creatingForUnitRule")
    protected fun <Input, Found> creating(
        rule: Rule<Actor, Unit, Found>,
        decide: (Domain, Actor, Input, Found) -> Outcome<*>,
    ) = creating(rule, { _: Input -> }, decide)

    /**
     * A creation with no input, guarded by a rule on the actor alone.
     */
    @JvmName("creatingWithNoInput")
    protected fun <Found> creating(
        rule: Rule<Actor, Unit, Found>,
        decide: (Domain, Actor, Found) -> Outcome<*>,
    ) = creating(rule, { _: Unit -> }) { domain, actor, _, found -> decide(domain, actor, found) }

    /**
     * A deletion with no rule. It allows the delete or refuses it, and names no topics: the tenant's jobs and pages go with it.
     */
    protected fun deleting(decide: (Domain, Actor) -> Access<Unit>) =
        deleting<Unit>({ _, _ -> }) { domain, actor, _ -> decide(domain, actor) }

    /**
     * A deletion guarded by a rule on the actor alone.
     */
    protected fun <Found> deleting(rule: Rule<Actor, Unit, Found>, decide: (Domain, Actor, Found) -> Access<Unit>) =
        deleting({ tracker, actor -> rule.found(tracker, ActorKey(actor, Unit)) }, decide)

    private fun <Input, Found> creating(
        key: (Input) -> Any?,
        found: (Tracker, Actor, Input) -> Found,
        decide: (Domain, Actor, Input, Found) -> Outcome<*>,
    ) = declared { name ->
        Creation(infra, Operation<Actor, Input, Tenant>(OperationName.of(name), key) { tracker, actor, input ->
            val allowed = found(tracker, actor, input)
            val tenants = tracker.tables.tenants()
            if (tenants.get(tracker.tenant) != null) return@Operation Rejected(FieldName.of("tenant"), "${tracker.tenant} already exists")
            val created = Tenant(tracker.tenant, infra.runtime.clock.instant()).also(tenants::insert)
            when (val decided = decide(domain(tracker.tables), actor, input, allowed)) {
                is Changes -> Changes.of(decided.topics, created)
                is Rejected -> decided
                Denied -> Denied
                Hidden -> Hidden
            }
        })
    }

    private fun <Found> deleting(found: (Tracker, Actor) -> Found, decide: (Domain, Actor, Found) -> Access<Unit>) = declared { name ->
        Deletion(infra, Operation<Actor, Unit, Unit>(OperationName.of(name), { null }) { tracker, actor, _ ->
            val allowed = found(tracker, actor)
            val tenants = tracker.tables.tenants()
            if (tenants.get(tracker.tenant) == null) return@Operation Rejected(FieldName.of("tenant"), "${tracker.tenant} doesn't exist")
            when (val access = decide(domain(tracker.tables), actor, allowed)) {
                is Allowed -> Changes.none().also { tenants.delete(tracker.tenant) }
                is Rejected -> access
                Denied -> Denied
                Hidden -> Hidden
            }
        })
    }
}

/**
 * A way to create a tenant, declared on a tenancy.
 */
class Creation<Actor, Input> internal constructor(private val infra: AppInfra, private val operation: Operation<Actor, Input, Tenant>) {
    /**
     * Creates the tenant, then runs the creation in it, as the actor, to write its first facts.
     */
    operator fun invoke(tenant: TenantId, actor: Actor, input: Input): Outcome<Tenant> = infra.scope(tenant).execute(operation, actor, input)
}

operator fun <Input> Creation<Unit, Input>.invoke(tenant: TenantId, input: Input) = invoke(tenant, Unit, input)

operator fun Creation<Unit, Unit>.invoke(tenant: TenantId) = invoke(tenant, Unit, Unit)

/**
 * A way to delete a tenant, declared on a tenancy.
 */
class Deletion<Actor> internal constructor(private val infra: AppInfra, private val operation: Operation<Actor, Unit, Unit>) {
    /**
     * Runs the deletion in the tenant, as the actor, then deletes the tenant and all its rows.
     */
    operator fun invoke(tenant: TenantId, actor: Actor): Outcome<Unit> {
        val scope = infra.scope(tenant)
        return scope.execute(operation, actor, Unit).also { if (it is Changes) scope.bus.publish(Existing.tenant.topic()) }
    }
}

operator fun Deletion<Unit>.invoke(tenant: TenantId) = invoke(tenant, Unit)

/**
 * A tenancy with nothing to do as a tenant comes or goes: `create(tenant)` and `delete(tenant)`.
 */
class PlainTenancy(infra: AppInfra) : Tenancy<Unit, Unit>(infra, {}) {
    val create by creating { _, _, _: Unit -> Changes.none() }

    val delete by deleting { _, _ -> Allowed(Unit) }
}

private fun Tables.tenants() = this(Tenants.TABLE, Tenant::class)

/**
 * The tenant's row, read inside it: null once the tenant is deleted.
 */
internal object Existing : Feature<Table<TenantId, Tenant>, Unit>({ tables -> tables.tenants() }) {
    val tenant by state { tenants -> tenants.first() }
}
