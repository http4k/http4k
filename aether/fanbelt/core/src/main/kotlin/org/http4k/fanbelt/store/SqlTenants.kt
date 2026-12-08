package org.http4k.fanbelt.store

import dev.forkhandles.values.Value
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.format.AutoMarshalling
import java.sql.Connection
import java.sql.SQLException
import kotlin.reflect.KClass

/**
 * The tenants in one SQL transaction, for a SQL library's document storage: each table's queries come from [documents]. Each attempt at the transaction runs in [attempt].
 */
class SqlTenants(
    private val json: AutoMarshalling,
    private val database: SqlDatabase,
    private val access: SqlAccess,
    private val connection: () -> Connection,
    private val documents: (TableName) -> SqlDocuments,
) : Tenants {
    private var claim = newClaim()
    private var begun = false

    /**
     * Runs one attempt at the transaction, which begins now, or at its first claim when the database [begins there][SqlDatabase.beginsAtClaim].
     */
    fun <R> attempt(work: () -> R): R {
        claim = newClaim()
        begun = false
        if (access.readOnly || !database.beginsAtClaim) begin()
        return work()
    }

    override fun tablesFor(tenant: TenantId, key: LockKey?): Tables {
        claim.claim(tenant, key)
        begin()
        return object : SqlTables {
            override val tenant = tenant

            override fun <ID : Value<*>, T : Identified<ID>> invoke(name: TableName, type: KClass<T>): Table<ID, T> =
                DocumentTable(json, documents(name), type, tenant, { tenant }, database::missingTenant) {}

            private val bound by lazy { connection().also { database.bind(it, tenant) } }

            override fun <R> sql(block: (TenantConnection) -> R): R {
                val held = bound
                return try {
                    block(TenantConnection(tenant, held))
                } catch (e: Exception) {
                    throw e.orNotFound(tenant, database::missingTenant)
                }
            }
        }
    }

    override fun globalTables(): GlobalTables {
        begin()
        return globalTables
    }

    private val globalTables = object : SqlGlobalTables {
        override fun <R> sql(block: (Connection) -> R): R = block(connection())

        override fun <ID : Value<*>, T : Identified<ID>> invoke(
            name: TableName,
            type: KClass<T>,
            owner: (ID) -> TenantId
        ): Table<ID, T> =
            DocumentTable(json, documents(name), type, null, owner, database::missingTenant) { claim.claim(it, null) }
    }

    private fun newClaim() = if (access.readOnly) TenantClaim.AnyTenant else TenantClaim.OneTenant(::lock)

    private fun lock(tenant: TenantId, key: LockKey?) = when {
        key != null && !begun -> database.lockThenBegin(connection(), tenant, key, ::begin)

        else -> {
            begin()
            database.lock(connection(), tenant, key)
        }
    }

    private fun begin() {
        if (begun) return
        access.begin(connection(), database)
        begun = true
    }
}

/**
 * A document table over the rows in scope: one tenant's, or every tenant's when [scope] is null. Each row belongs to its owner, who is claimed before a write.
 */
private class DocumentTable<ID : Value<*>, T : Identified<ID>>(
    private val json: AutoMarshalling,
    private val documents: SqlDocuments,
    private val rowType: KClass<T>,
    private val scope: TenantId?,
    private val owner: (ID) -> TenantId,
    private val missingTenant: (SQLException) -> Boolean,
    private val claimed: (TenantId) -> Unit,
) : Table<ID, T> {
    override fun page(where: Where<T>, order: Order<T>, after: Cursor?, limit: Int?): Rows<T> {
        order.checkPage(after, limit)
        if (order is Order.By) return Rows(documents.sorted(scope, where, order, limit).map(::decode), null)
        val rows = documents.inOrder(scope, where, after?.value, order == Order.Newest, limit?.plus(1))
        return pageOf(rows, limit, { it.first }) { decode(it.second) }
    }

    override fun count(where: Where<T>) = documents.count(scope, where)

    override fun get(id: ID) = documents.get(owner(id), id.key())?.let(::decode)

    override fun insert(row: T) {
        val tenant = owner(row.id).also(claimed)
        try {
            documents.insert(tenant, row.id.key(), json.asFormatString(row))
        } catch (e: Exception) {
            throw e.orNotFound(tenant, missingTenant)
        }
    }

    override fun update(id: ID, change: (T) -> T) {
        val tenant = owner(id).also(claimed)
        val current = get(id) ?: return
        documents.update(tenant, id.key(), json.asFormatString(change(current).sameId(id)))
    }

    override fun delete(id: ID) {
        val tenant = owner(id).also(claimed)
        documents.delete(tenant, id.key())
    }

    override fun delete(where: Where<T>) {
        documents.owners(scope, where).forEach(claimed)
        documents.delete(scope, where)
    }

    private fun decode(document: String) = json.asA(document, rowType)

    private fun ID.key() = value.toString()
}

/**
 * A write the database refused because its tenant has no row is a write to a tenant that doesn't exist.
 */
private fun Exception.orNotFound(tenant: TenantId, missingTenant: (SQLException) -> Boolean) =
    if (sqlFailure()?.let(missingTenant) == true) TenantNotFound(tenant) else this

private fun Throwable.sqlFailure() = generateSequence(this, Throwable::cause).filterIsInstance<SQLException>().firstOrNull()
