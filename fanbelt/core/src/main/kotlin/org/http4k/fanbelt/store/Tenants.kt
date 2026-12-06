package org.http4k.fanbelt.store

import dev.forkhandles.values.Value
import org.http4k.fanbelt.tenancy.TenantId
import kotlin.reflect.KClass

/**
 * The tenants in a transaction.
 */
interface Tenants {
    fun tables(tenant: TenantId, key: LockKey? = null): Tables

    fun <T> having(name: TableName, where: Where<T>): Set<TenantId>

    fun <ID : Value<*>, T : Identified<ID>> page(name: TableName, type: KClass<T>, after: Cursor?, limit: Int): Rows<T>
}
