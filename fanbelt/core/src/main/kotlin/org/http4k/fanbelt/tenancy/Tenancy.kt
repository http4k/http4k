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
import org.http4k.fanbelt.job.Jobs
import org.http4k.fanbelt.state.State
import org.http4k.fanbelt.state.topic
import org.http4k.fanbelt.store.Identified
import org.http4k.fanbelt.store.Table
import org.http4k.fanbelt.store.TableName
import org.http4k.fanbelt.store.Tenants
import org.http4k.fanbelt.store.everything
import org.http4k.fanbelt.store.first
import kotlin.reflect.KClass

/**
 * Which tenants exist, and how one is created and deleted. Each tenant's record is the app's own row; a tenant exists while its record does.
 */
class Tenancy<Actor, Input, Record : Identified<TenantId>> @PublishedApi internal constructor(
    internal val infra: AppInfra,
    private val type: KClass<Record>,
    private val tables: Set<TableName>,
    private val create: Operation<Actor, Input, Record>,
    private val delete: Operation<Actor, Unit, Unit>,
) {
    private val records = TenantRecords(type)

    /**
     * This tenant's record, read inside it: null when the tenant doesn't exist.
     */
    val record: State<Unit, Record?> = records.record

    /**
     * Creates the tenant by running the operation in it
     */
    fun create(tenant: TenantId, actor: Actor, input: Input): Outcome<Record> =
        infra.scope(tenant).execute(create, actor, input) { tables, created ->
            require(created.result.id == tenant) { "The record is for ${created.result.id}, so it can't create $tenant" }
            tables(Tenants.TABLE, type).keep(created.result)
        }

    /**
     * Deletes the tenant by running the delete operation in it
     */
    fun delete(tenant: TenantId, actor: Actor): Outcome<Unit> {
        val scope = infra.scope(tenant)
        return scope.execute(delete, actor, Unit) { owned, _ ->
            if (owned(Tenants.TABLE, type).get(tenant) == null) throw Refused(Rejected(FieldName.of("tenant"), "$tenant doesn't exist"))
            (tables + Jobs.TABLE + Tenants.TABLE).forEach { owned(it, Unread::class).delete(everything()) }
        }.also { if (it is Changes) scope.bus.publish(records.record.topic()) }
    }

    /**
     * Reads the tenants' records
     */
    fun <R> read(block: (Table<TenantId, Record>) -> R): R = infra.storage.read { block(it.globalTables().tenants(type)) }
}

/**
 * A tenancy whose records are created as they are given, and deleted whenever asked. A delete removes the tenant's rows in [tables].
 */
inline fun <reified Record : Identified<TenantId>> Tenancy(infra: AppInfra, tables: Set<TableName>): Tenancy<Unit, Record, Record> =
    Tenancy(infra, Record::class, tables, recordItself(), deleteAlways())

/**
 * A tenancy whose tenants are created by the app's operation, and deleted when its delete operation allows. A delete removes the tenant's rows in [tables].
 */
inline fun <Actor, Input, reified Record : Identified<TenantId>> Tenancy(
    infra: AppInfra,
    tables: Set<TableName>,
    create: Operation<Actor, Input, Record>,
    delete: Operation<Actor, Unit, Unit> = deleteAlways(),
): Tenancy<Actor, Input, Record> = Tenancy(infra, Record::class, tables, create, delete)

fun <Record : Identified<TenantId>> Tenancy<Unit, Record, Record>.create(record: Record) = create(record.id, Unit, record)

fun <Record : Identified<TenantId>> Tenancy<Unit, Record, Record>.delete(tenant: TenantId) = delete(tenant, Unit)

@PublishedApi
internal fun <Record : Any> recordItself() = Operation<Unit, Record, Record>(OperationName.of("create"), { null }, { _, _, record -> Changes.of(emptySet(), record) })

@PublishedApi
internal fun <Actor> deleteAlways() = Operation<Actor, Unit, Unit>(OperationName.of("delete"), { null }, { _, _, _ -> Changes.of(emptySet(), Unit) })

private class TenantRecords<Record : Identified<TenantId>>(type: KClass<Record>) :
    Feature<Table<TenantId, Record>, Unit>({ tables -> tables(Tenants.TABLE, type) }) {
    val record by state { records -> records.first() }
}

private fun <Record : Identified<TenantId>> Table<TenantId, Record>.keep(record: Record) {
    if (get(record.id) != null) throw Refused(Rejected(FieldName.of("tenant"), "${record.id} already exists"))
    insert(record)
}

private data class Unread(override val id: TenantId) : Identified<TenantId>
