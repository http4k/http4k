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
import org.http4k.fanbelt.store.Table
import org.http4k.fanbelt.store.Tables
import org.http4k.fanbelt.store.Tenants
import org.http4k.fanbelt.store.first

/**
 * How a tenant is created and deleted: its creations and deletions run in the tenant over the domain, as a feature's operations do, and Fanbelt keeps the tenant's row around them. A creation or deletion runs on the infra it is given: `theatres.open(infra, tenant, actor, input)`.
 */
abstract class Tenancy<Domain, Actor : Any>(private val domain: (Tables) -> Domain) {
    /**
     * A tenancy over the feature's domain, so its creations and deletions share the feature's rules.
     */
    constructor(feature: Feature<Domain, Actor>) : this(feature.domain)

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
        deleting({ _, _ -> }) { domain, actor, _ -> decide(domain, actor) }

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
        Creating(Operation<Actor, Input, Tenant>(OperationName.of(name), key) { tracker, actor, input ->
            val allowed = found(tracker, actor, input)
            val tenants = tracker.tables.tenants()
            if (tenants.get(tracker.tenant) != null) return@Operation Rejected(FieldName.of("tenant"), "${tracker.tenant} already exists")
            val created = Tenant(tracker.tenant, tracker.now).also(tenants::insert)
            when (val decided = decide(domain(tracker.tables), actor, input, allowed)) {
                is Changes -> Changes.of(decided.topics, created)
                is Rejected -> decided
                Denied -> Denied
                Hidden -> Hidden
            }
        })
    }

    private fun <Found> deleting(found: (Tracker, Actor) -> Found, decide: (Domain, Actor, Found) -> Access<Unit>) = declared { name ->
        Deleting(Operation<Actor, Unit, Unit>(OperationName.of(name), { null }) { tracker, actor, _ ->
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
class Creating<Actor, Input> internal constructor(private val operation: Operation<Actor, Input, Tenant>) {
    /**
     * Creates the tenant on the infra, then runs the creation in it, as the actor, to write its first facts.
     */
    operator fun invoke(infra: AppInfra, tenant: TenantId, actor: Actor, input: Input): Outcome<Tenant> = infra.scope(tenant).execute(operation, actor, input)
}

/**
 * Creates the tenant with a creation that has no actor.
 */
operator fun <Input> Creating<Unit, Input>.invoke(infra: AppInfra, tenant: TenantId, input: Input) = this(infra, tenant, Unit, input)

/**
 * Creates the tenant with a creation that has no actor or input.
 */
operator fun Creating<Unit, Unit>.invoke(infra: AppInfra, tenant: TenantId) = this(infra, tenant, Unit, Unit)

/**
 * A way to delete a tenant, declared on a tenancy.
 */
class Deleting<Actor> internal constructor(private val operation: Operation<Actor, Unit, Unit>) {
    /**
     * Runs the deletion in the tenant on the infra, as the actor, then deletes the tenant and all its rows.
     */
    operator fun invoke(infra: AppInfra, tenant: TenantId, actor: Actor): Outcome<Unit> =
        infra.scope(tenant).let { scope -> scope.execute(operation, actor, Unit).also { if (it is Changes) scope.bus.publish(Existing.tenant.topic()) } }
}

/**
 * Deletes the tenant with a deletion that has no actor.
 */
operator fun Deleting<Unit>.invoke(infra: AppInfra, tenant: TenantId) = this(infra, tenant, Unit)

/**
 * A tenancy with nothing to do as a tenant comes or goes: `PlainTenancy.create(infra, tenant)` and `PlainTenancy.delete(infra, tenant)`.
 */
object PlainTenancy : Tenancy<Unit, Unit>({}) {
    val create by creating { _, _, _: Unit -> Changes.none() }

    val delete by deleting { _, _ -> Allowed(Unit) }
}

internal fun Tables.tenants() = this(Tenants.TABLE, Tenant::class)

/**
 * The tenant's row, read inside it: null once the tenant is deleted.
 */
internal object Existing : Feature<Table<TenantId, Tenant>, Unit>({ tables -> tables.tenants() }) {
    val tenant by state { tenants -> tenants.first() }
}
