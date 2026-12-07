package org.http4k.fanbelt.store

import org.http4k.fanbelt.store.Order.Oldest
import org.http4k.fanbelt.tenancy.TenantId
import java.sql.Connection

/**
 * A table keyed by tenant, read across every tenant, a page at a time.
 */
class Directory<T : Identified<TenantId>> internal constructor(private val table: Table<TenantId, T>, private val global: GlobalTables) {
    fun page(where: Where<T> = everything(), order: Order<T> = Oldest, after: Cursor? = null, limit: Int? = null): Rows<T> =
        table.page(where, order, after, limit)

    fun <R> sql(block: (Connection) -> R): R = when (global) {
        is SqlGlobalTables -> global.sql(block)
        else -> error("${global::class.simpleName} has no SQL connection")
    }
}

internal interface SqlGlobalTables : GlobalTables {
    fun <R> sql(block: (Connection) -> R): R
}
