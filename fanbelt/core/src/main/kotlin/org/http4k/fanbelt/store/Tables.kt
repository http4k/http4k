package org.http4k.fanbelt.store

import dev.forkhandles.values.Value
import org.http4k.fanbelt.tenancy.TenantId
import kotlin.reflect.KClass

/**
 * One tenant's tables within a transaction.
 */
interface Tables {
    operator fun <ID : Value<*>, T : Identified<ID>> invoke(name: TableName, type: KClass<T>): Table<ID, T>
}

inline operator fun <ID : Value<*>, reified T : Identified<ID>> Tables.invoke(name: TableName) = this(name, T::class)

/**
 * The tenant's record, with the tenant as its id. A create operation inserts it before any other row of the tenant's.
 */
fun <Record : Identified<TenantId>> Tables.record(type: KClass<Record>): Table<TenantId, Record> = this(Tenants.TABLE, type)
