package org.http4k.fanbelt.store

import org.http4k.fanbelt.tenancy.TenantId

/**
 * One SQL library's queries on one document table.
 */
interface SqlDocuments {
    fun get(tenant: TenantId, id: String): String?

    fun insert(tenant: TenantId, id: String, document: String)

    fun update(tenant: TenantId, id: String, document: String)

    fun delete(tenant: TenantId, id: String)

    fun <T> count(tenant: TenantId?, where: Where<T>): Int

    /**
     * The `seq` and document of the rows that match, in `seq` order, starting after [after] when it's given.
     */
    fun <T> inOrder(tenant: TenantId?, where: Where<T>, after: Long?, newest: Boolean, limit: Int?): List<Pair<Long, String>>

    /**
     * The documents of the rows that match, ordered by the field, then by `seq`. Rows without the field sort last.
     */
    fun <T> sorted(tenant: TenantId?, where: Where<T>, order: Order.By<T>, limit: Int?): List<String>

    /**
     * The tenants that own the rows that match.
     */
    fun <T> owners(tenant: TenantId?, where: Where<T>): List<TenantId>

    fun <T> delete(tenant: TenantId?, where: Where<T>)
}
