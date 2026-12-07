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
import org.http4k.fanbelt.input.FieldName
import org.http4k.fanbelt.state.Tracker
import org.http4k.fanbelt.store.Table
import org.http4k.fanbelt.store.Tables
import org.http4k.fanbelt.store.Tenants
import org.http4k.fanbelt.store.first

/**
 * How a tenant is created and deleted: its creations and deletions run in the tenant over the domain, as a feature's operations do, and Fanbelt keeps the tenant's row around them. `infra.create(…)` and `infra.delete(…)` run them.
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
        Creation(Operation<Actor, Input, Tenant>(OperationName.of(name), key) { tracker, actor, input ->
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
        Deletion(Operation<Actor, Unit, Unit>(OperationName.of(name), { null }) { tracker, actor, _ ->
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
 * A way to create a tenant, declared on a tenancy: `infra.create(creation, tenant, actor, input)` runs it.
 */
class Creation<Actor, Input> internal constructor(internal val operation: Operation<Actor, Input, Tenant>)

/**
 * A way to delete a tenant, declared on a tenancy: `infra.delete(deletion, tenant, actor)` runs it.
 */
class Deletion<Actor> internal constructor(internal val operation: Operation<Actor, Unit, Unit>)

/**
 * A tenancy with nothing to do as a tenant comes or goes: `infra.create(PlainTenancy.create, tenant)` and `infra.delete(PlainTenancy.delete, tenant)`.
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
