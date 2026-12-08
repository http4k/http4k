package org.http4k.fanbelt.store.memory

import dev.forkhandles.tx.RetryPolicy
import dev.forkhandles.tx.Transactional
import dev.forkhandles.tx.increasingBackoff
import dev.forkhandles.tx.maxAttempts
import dev.forkhandles.tx.mem.InMemoryTransaction
import dev.forkhandles.tx.mem.InMemoryTransactor
import dev.forkhandles.tx.withAdditiveJitter
import dev.forkhandles.values.Value
import org.http4k.fanbelt.store.Cursor
import org.http4k.fanbelt.store.DocumentStorage
import org.http4k.fanbelt.store.GlobalTables
import org.http4k.fanbelt.store.Identified
import org.http4k.fanbelt.store.InProcessLocks
import org.http4k.fanbelt.store.LockKey
import org.http4k.fanbelt.store.Order
import org.http4k.fanbelt.store.Rows
import org.http4k.fanbelt.store.Table
import org.http4k.fanbelt.store.TableName
import org.http4k.fanbelt.store.Tables
import org.http4k.fanbelt.store.TenantClaim
import org.http4k.fanbelt.store.TenantNotFound
import org.http4k.fanbelt.store.Tenants
import org.http4k.fanbelt.store.Where
import org.http4k.fanbelt.store.checkPage
import org.http4k.fanbelt.store.pageOf
import org.http4k.fanbelt.store.sameId
import org.http4k.fanbelt.tenancy.TenantId
import java.time.Duration
import java.util.concurrent.atomic.AtomicLong
import kotlin.reflect.KClass

/**
 * Document storage in memory, for one node and for tests.
 */
fun InMemoryDocumentStorage(
    retryPolicy: RetryPolicy = increasingBackoff(Duration.ofMillis(1)).withAdditiveJitter().maxAttempts(50),
): DocumentStorage {
    val seqs = AtomicLong()
    return InMemoryStorage(InMemoryTransactor(emptyMap(), { tx -> tx }, retryPolicy), seqs)
}

private class InMemoryStorage(private val transactor: Transactional<InMemoryTransaction<TenantRows>>, private val seqs: AtomicLong) : DocumentStorage {
    override val locks = InProcessLocks()
    override fun <R> write(work: (Tenants) -> R) = transactor.perform { work(InMemoryTenants(it, seqs, TenantClaim.OneTenant { _, _ -> }, writable = true)) }
    override fun <R> read(work: (Tenants) -> R) = transactor.perform { work(InMemoryTenants(it, seqs, TenantClaim.AnyTenant, writable = false)) }
}

private class Stored(val seq: Long, val row: Identified<*>)

private typealias TenantRows = Map<TenantId, Map<TableName, List<Stored>>>

private class InMemoryTenants(
    private val tx: InMemoryTransaction<TenantRows>,
    private val seqs: AtomicLong,
    private val claim: TenantClaim,
    private val writable: Boolean,
) : Tenants {
    override fun tenantTables(tenant: TenantId, key: LockKey?): Tables {
        claim.claim(tenant, key)
        return object : Tables {
            override val tenant = tenant

            override fun <ID : Value<*>, T : Identified<ID>> invoke(name: TableName, type: KClass<T>): Table<ID, T> =
                InMemoryTable(name, type, { listOf(tenant) }, { tenant }, {})
        }
    }

    override fun globalTables() = object : GlobalTables {
        override fun <ID : Value<*>, T : Identified<ID>> invoke(name: TableName, type: KClass<T>, owner: (ID) -> TenantId): Table<ID, T> =
            InMemoryTable(name, type, { tx.state.keys }, owner) { claim.claim(it, null) }
    }

    /**
     * A table over the rows of the tenants in scope, where each row belongs to its owner, who is claimed before a write.
     */
    private inner class InMemoryTable<ID : Value<*>, T : Identified<ID>>(
        private val name: TableName,
        private val type: KClass<T>,
        private val scope: () -> Collection<TenantId>,
        private val owner: (ID) -> TenantId,
        private val claimed: (TenantId) -> Unit,
    ) : Table<ID, T> {
        override fun page(where: Where<T>, order: Order<T>, after: Cursor?, limit: Int?) = inScope().page(type, where, order, after, limit)

        override fun count(where: Where<T>) = inScope().count { where.matches(it.row()) }

        override fun get(id: ID) = owned(owner(id)).firstOrNull { it.row().id == id }?.row()

        override fun insert(row: T) = write(owner(row.id).also(::exists)) { rows ->
            check(rows.none { it.row().id == row.id }) { "$name already has a row ${row.id} for ${owner(row.id)}" }
            rows + Stored(seqs.incrementAndGet(), row)
        }

        override fun update(id: ID, change: (T) -> T) =
            write(owner(id)) { rows -> rows.map { if (it.row().id == id) Stored(it.seq, change(it.row()).sameId(id)) else it } }

        override fun delete(id: ID) = write(owner(id)) { rows -> rows.filterNot { it.row().id == id } }

        override fun delete(where: Where<T>) {
            val owning = scope().filter { tenant -> owned(tenant).any { it.matches(where) } }
            owning.forEach(claimed)
            owning.forEach { tenant -> write(tenant) { rows -> rows.filterNot { it.matches(where) } } }
        }

        private fun Stored.matches(where: Where<T>) = where.clauses.isEmpty() || where.matches(row())

        private fun inScope() = scope().flatMap(::owned).sortedBy(Stored::seq)

        private fun owned(tenant: TenantId) = tx.state[tenant].orEmpty()[name].orEmpty()

        private fun Stored.row() = type.java.cast(row)

        // A row belongs to its tenant's row, as the SQL tables' foreign keys require.
        private fun exists(tenant: TenantId) {
            if (name != Tenants.TABLE && tx.state[tenant].orEmpty()[Tenants.TABLE].isNullOrEmpty()) throw TenantNotFound(tenant)
        }

        private fun write(tenant: TenantId, change: (List<Stored>) -> List<Stored>) {
            claimed(tenant)
            check(writable) { "A read is read-only: it can't write $name for $tenant" }
            val before = owned(tenant)
            val after = change(before)
            tx.state = when {
                name == Tenants.TABLE && before.isNotEmpty() && after.isEmpty() -> tx.state - tenant
                else -> tx.state + (tenant to (tx.state[tenant].orEmpty() + (name to after)))
            }
        }
    }
}

/**
 * A page of these rows, which are in seq order.
 */
private fun <T : Any> List<Stored>.page(type: KClass<T>, where: Where<T>, order: Order<T>, after: Cursor?, limit: Int?): Rows<T> {
    order.checkPage(after, limit)
    val row = { stored: Stored -> type.java.cast(stored.row) }
    val filtered = filter { where.matches(row(it)) }
    if (order is Order.By) {
        val byField = compareBy<Pair<Stored, Comparable<*>?>>({ it.second == null }, { it.second })
        val sorted = filtered.map { it to order.key(row(it)) }.sortedWith(if (order.descending) byField.reversed() else byField).map { it.first }
        return Rows((if (limit == null) sorted else sorted.take(limit)).map(row), null)
    }
    val ordered = if (order == Order.Newest) filtered.reversed() else filtered
    val matching = ordered.filter { after == null || if (order == Order.Newest) it.seq < after.value else it.seq > after.value }
    return pageOf(matching, limit, Stored::seq, row)
}
