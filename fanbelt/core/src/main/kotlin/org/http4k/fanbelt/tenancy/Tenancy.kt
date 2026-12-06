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
import org.http4k.fanbelt.store.Cursor
import org.http4k.fanbelt.store.Identified
import org.http4k.fanbelt.store.Rows
import org.http4k.fanbelt.store.Table
import org.http4k.fanbelt.store.TableName
import org.http4k.fanbelt.store.Tables
import org.http4k.fanbelt.store.first
import kotlin.reflect.KClass

/**
 * Which tenants exist, and how one is created. Each tenant's record is the app's own row; a tenant exists while its record does.
 * The create operation writes a new tenant's first facts and returns its record, or rejects it.
 */
class Tenancy<Actor, Input, Record : Identified<TenantId>> @PublishedApi internal constructor(
    private val infra: AppInfra,
    private val type: KClass<Record>,
    private val create: Operation<Actor, Input, Record>,
) {
    private val records = TenantRecords(type)

    /**
     * This tenant's record, read inside it: null when the tenant doesn't exist.
     */
    val record: State<Unit, Record?> = records.record

    /**
     * Creates the tenant by running the operation in it, as the actor, and keeps the record it returns.
     */
    fun create(tenant: TenantId, actor: Actor, input: Input): Outcome<Record> =
        infra.scope(tenant).execute(create, actor, input) { tables, created -> records.keep(tables, tenant, created.result) }

    fun exists(tenant: TenantId): Boolean = infra.scope(tenant).read(record) != null

    /**
     * A page of the tenants' records, oldest first.
     */
    fun page(after: Cursor? = null, limit: Int): Rows<Record> = infra.storage.read { it.page(TABLE, type, after, limit) }

    companion object {
        val TABLE = TableName.of("fanbelt_tenants")
    }
}

/**
 * A tenancy whose records are created as they are given.
 */
inline fun <reified Record : Identified<TenantId>> Tenancy(infra: AppInfra): Tenancy<Unit, Record, Record> =
    Tenancy(infra, Record::class, recordItself())

/**
 * A tenancy whose tenants are created by the app's operation.
 */
inline fun <Actor, Input, reified Record : Identified<TenantId>> Tenancy(infra: AppInfra, create: Operation<Actor, Input, Record>): Tenancy<Actor, Input, Record> =
    Tenancy(infra, Record::class, create)

/**
 * Creates the tenant the record names.
 */
fun <Record : Identified<TenantId>> Tenancy<Unit, Record, Record>.create(record: Record) = create(record.id, Unit, record)

@PublishedApi
internal fun <Record : Any> recordItself() = Operation<Unit, Record, Record>(OperationName.of("create"), { null }, { _, _, record -> Changes.of(emptySet(), record) })

private class TenantRecords<Record : Identified<TenantId>>(private val type: KClass<Record>) :
    Feature<Table<TenantId, Record>, Unit>({ tables -> tables(Tenancy.TABLE, type) }) {
    val record by state { records -> records.first() }

    fun keep(tables: Tables, tenant: TenantId, record: Record) {
        require(record.id == tenant) { "The record is for ${record.id}, so it can't create $tenant" }
        val records = tables(Tenancy.TABLE, type)
        if (records.get(tenant) != null) throw Refused(Rejected(FieldName.of("tenant"), "$tenant already exists"))
        records.insert(record)
    }
}
