package org.http4k.fanbelt.tenancy

import org.http4k.fanbelt.feature.Changes
import org.http4k.fanbelt.feature.Denied
import org.http4k.fanbelt.feature.Feature
import org.http4k.fanbelt.feature.Hidden
import org.http4k.fanbelt.feature.Operation
import org.http4k.fanbelt.feature.OperationName
import org.http4k.fanbelt.feature.Outcome
import org.http4k.fanbelt.feature.Refused
import org.http4k.fanbelt.feature.Rejected
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.input.FieldName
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
 * Which tenants exist, and how one is created and deleted. Fanbelt keeps each tenant's row; the app keeps its own facts about a tenant in its own tables.
 */
class Tenancy<Actor, Input>(
    internal val infra: AppInfra,
    private val create: Operation<Actor, Input, *>,
    private val delete: Operation<Actor, Unit, Unit> = deleteAlways(),
) {
    private val createUnlessExists = Operation<Actor, Input, Tenant>(create.name, create.key) { tracker, actor, input ->
        val tenants = tracker.tables.tenants()
        if (tenants.get(tracker.tenant) != null) return@Operation Rejected(FieldName.of("tenant"), "${tracker.tenant} already exists")
        val created = Tenant(tracker.tenant, infra.runtime.clock.instant()).also(tenants::insert)
        when (val decided = create.decide(tracker, actor, input)) {
            is Changes -> Changes.of(decided.topics, created)
            is Rejected -> decided
            Denied -> Denied
            Hidden -> Hidden
        }
    }

    /**
     * Creates the tenant, then runs the create operation in it, as the actor, to write its first facts.
     */
    fun create(tenant: TenantId, actor: Actor, input: Input): Outcome<Tenant> = infra.scope(tenant).execute(createUnlessExists, actor, input)

    /**
     * Runs the delete operation in the tenant, as the actor, then deletes the tenant and all its rows.
     */
    fun delete(tenant: TenantId, actor: Actor): Outcome<Unit> {
        val scope = infra.scope(tenant)
        return scope.execute(delete, actor, Unit) { tables, _ ->
            val tenants = tables.tenants()
            if (tenants.get(tenant) == null) throw Refused(Rejected(FieldName.of("tenant"), "$tenant doesn't exist"))
            tenants.delete(tenant)
        }.also { if (it is Changes) scope.bus.publish(Existing.tenant.topic()) }
    }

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
}

/**
 * A tenancy whose tenants are created and deleted whenever asked.
 */
fun Tenancy(infra: AppInfra): Tenancy<Unit, Unit> = Tenancy(infra, createOnly)

fun Tenancy<Unit, Unit>.create(tenant: TenantId) = create(tenant, Unit, Unit)

fun Tenancy<Unit, Unit>.delete(tenant: TenantId) = delete(tenant, Unit)

private val createOnly = Operation<Unit, Unit, Unit>(OperationName.of("create"), { null }) { _, _, _ -> Changes.of(emptySet(), Unit) }

private fun <Actor> deleteAlways() = Operation<Actor, Unit, Unit>(OperationName.of("delete"), { null }, { _, _, _ -> Changes.of(emptySet(), Unit) })

private fun Tables.tenants() = this(Tenants.TABLE, Tenant::class)

/**
 * The tenant's row, read inside it: null once the tenant is deleted.
 */
internal object Existing : Feature<Table<TenantId, Tenant>, Unit>({ tables -> tables.tenants() }) {
    val tenant by state { tenants -> tenants.first() }
}
