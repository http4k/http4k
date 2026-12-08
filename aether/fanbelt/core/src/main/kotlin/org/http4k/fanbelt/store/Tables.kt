package org.http4k.fanbelt.store

import dev.forkhandles.values.Value
import org.http4k.fanbelt.tenancy.TenantId
import kotlin.reflect.KClass

/**
 * One tenant's tables within a transaction.
 */
interface Tables {
    val tenant: TenantId

    operator fun <ID : Value<*>, T : Identified<ID>> invoke(name: TableName, type: KClass<T>): Table<ID, T>
}

inline operator fun <ID : Value<*>, reified T : Identified<ID>> Tables.invoke(name: TableName) = this(name, T::class)
