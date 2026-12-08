package org.http4k.fanbelt.store

import dev.forkhandles.values.Value
import org.http4k.fanbelt.tenancy.TenantId
import kotlin.reflect.KClass

/**
 * Tables across every tenant.
 */
interface GlobalTables {
    operator fun <ID : Value<*>, T : Identified<ID>> invoke(name: TableName, type: KClass<T>, owner: (ID) -> TenantId): Table<ID, T>
}
