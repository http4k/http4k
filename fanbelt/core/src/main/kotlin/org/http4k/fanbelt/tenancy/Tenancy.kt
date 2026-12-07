package org.http4k.fanbelt.tenancy

import org.http4k.fanbelt.feature.Changes
import org.http4k.fanbelt.feature.Feature
import org.http4k.fanbelt.feature.Operation
import org.http4k.fanbelt.feature.OperationName
import org.http4k.fanbelt.feature.Outcome
import org.http4k.fanbelt.feature.Refused
import org.http4k.fanbelt.feature.Rejected
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.input.FieldName
import org.http4k.fanbelt.state.State
import org.http4k.fanbelt.state.topic
import org.http4k.fanbelt.store.Identified
import org.http4k.fanbelt.store.Table
import org.http4k.fanbelt.store.first
import org.http4k.fanbelt.store.record
import kotlin.reflect.KClass

/**
 * Which tenants exist, and how one is created and deleted. Each tenant's record is the app's own row; a tenant exists while its record does.
 */
class Tenancy<Actor, Input, Record : Identified<TenantId>> @PublishedApi internal constructor(
    internal val infra: AppInfra,
    private val type: KClass<Record>,
    private val create: Operation<Actor, Input, Record>,
    private val delete: Operation<Actor, Unit, Unit>,
) {
    private val records = TenantRecords(type)

    /**
     * This tenant's record, read inside it: null when the tenant doesn't exist.
     */
    val record: State<Unit, Record?> = records.record

    private val createUnlessExists = Operation<Actor, Input, Record>(create.name, create.key) { tracker, actor, input ->
        when (tracker.tables.record(type).get(tracker.tenant)) {
            null -> create.decide(tracker, actor, input)
            else -> Rejected(FieldName.of("tenant"), "${tracker.tenant} already exists")
        }
    }

    /**
     * Creates the tenant by running the operation in it. The operation keeps the tenant's record, before its other rows.
     */
    fun create(tenant: TenantId, actor: Actor, input: Input): Outcome<Record> =
        infra.scope(tenant).execute(createUnlessExists, actor, input) { tables, created ->
            require(created.result.id == tenant && tables.record(type).get(tenant) != null) { "A create operation keeps the tenant's record, with $tenant as its id" }
        }

    /**
     * Deletes the tenant by running the delete operation in it. Deleting its record deletes all its rows.
     */
    fun delete(tenant: TenantId, actor: Actor): Outcome<Unit> {
        val scope = infra.scope(tenant)
        return scope.execute(delete, actor, Unit) { owned, _ ->
            val kept = owned.record(type)
            if (kept.get(tenant) == null) throw Refused(Rejected(FieldName.of("tenant"), "$tenant doesn't exist"))
            kept.delete(tenant)
        }.also { if (it is Changes) scope.bus.publish(records.record.topic()) }
    }

    /**
     * Reads the tenants' records
     */
    fun <R> read(block: (Table<TenantId, Record>) -> R): R = infra.storage.read { block(it.globalTables().tenants(type)) }
}

/**
 * A tenancy whose records are created as they are given, and deleted whenever asked.
 */
inline fun <reified Record : Identified<TenantId>> Tenancy(infra: AppInfra): Tenancy<Unit, Record, Record> =
    Tenancy(infra, Record::class, recordItself(Record::class), deleteAlways())

/**
 * A tenancy whose tenants are created by the app's operation, and deleted when its delete operation allows.
 */
inline fun <Actor, Input, reified Record : Identified<TenantId>> Tenancy(
    infra: AppInfra,
    create: Operation<Actor, Input, Record>,
    delete: Operation<Actor, Unit, Unit> = deleteAlways(),
): Tenancy<Actor, Input, Record> = Tenancy(infra, Record::class, create, delete)

fun <Record : Identified<TenantId>> Tenancy<Unit, Record, Record>.create(record: Record) = create(record.id, Unit, record)

fun <Record : Identified<TenantId>> Tenancy<Unit, Record, Record>.delete(tenant: TenantId) = delete(tenant, Unit)

@PublishedApi
internal fun <Record : Identified<TenantId>> recordItself(type: KClass<Record>) = Operation<Unit, Record, Record>(OperationName.of("create"), { null }) { tracker, _, record ->
    tracker.tables.record(type).insert(record)
    Changes.of(emptySet(), record)
}

@PublishedApi
internal fun <Actor> deleteAlways() = Operation<Actor, Unit, Unit>(OperationName.of("delete"), { null }, { _, _, _ -> Changes.of(emptySet(), Unit) })

private class TenantRecords<Record : Identified<TenantId>>(type: KClass<Record>) :
    Feature<Table<TenantId, Record>, Unit>({ tables -> tables.record(type) }) {
    val record by state { records -> records.first() }
}
