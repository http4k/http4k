package org.http4k.fanbelt.store

import org.http4k.fanbelt.tenancy.Tenant
import org.http4k.fanbelt.tenancy.TenantId

/**
 * The tenants in a transaction.
 */
interface Tenants {
    fun tablesFor(tenant: TenantId, key: LockKey? = null): Tables

    fun globalTables(): GlobalTables

    companion object {
        val TABLE = TableName.of("fanbelt_tenants")
    }
}

/**
 * The table of every tenant there is.
 */
fun Tenants.tenantTable(): Table<TenantId, Tenant> = globalTables()(Tenants.TABLE, Tenant::class) { it }
