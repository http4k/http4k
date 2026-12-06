package org.http4k.fanbelt.store.exposed

import dev.forkhandles.tx.RetryPolicy
import dev.forkhandles.tx.Transactor
import dev.forkhandles.tx.increasingBackoff
import dev.forkhandles.tx.maxAttempts
import dev.forkhandles.tx.withAdditiveJitter
import dev.forkhandles.values.Value
import org.http4k.events.Events
import org.http4k.fanbelt.store.Among
import org.http4k.fanbelt.store.AnyOf
import org.http4k.fanbelt.store.Clause
import org.http4k.fanbelt.store.Containing
import org.http4k.fanbelt.store.Cursor
import org.http4k.fanbelt.store.DocumentStorage
import org.http4k.fanbelt.store.Identified
import org.http4k.fanbelt.store.Isolation
import org.http4k.fanbelt.store.LockKey
import org.http4k.fanbelt.store.Locks
import org.http4k.fanbelt.store.Order
import org.http4k.fanbelt.store.Range
import org.http4k.fanbelt.store.Rows
import org.http4k.fanbelt.store.SqlDatabase
import org.http4k.fanbelt.store.SqlTables
import org.http4k.fanbelt.store.Table
import org.http4k.fanbelt.store.TableName
import org.http4k.fanbelt.store.Tables
import org.http4k.fanbelt.store.TenantConnection
import org.http4k.fanbelt.store.Tenants
import org.http4k.fanbelt.store.Where
import org.http4k.fanbelt.store.checkPage
import org.http4k.fanbelt.store.pageOf
import org.http4k.fanbelt.store.release
import org.http4k.fanbelt.store.sameId
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.format.AutoMarshalling
import org.http4k.format.AutoMarshallingJson
import org.jetbrains.exposed.v1.core.EqOp
import org.jetbrains.exposed.v1.core.GreaterEqOp
import org.jetbrains.exposed.v1.core.GreaterOp
import org.jetbrains.exposed.v1.core.InternalApi
import org.jetbrains.exposed.v1.core.IsNullOp
import org.jetbrains.exposed.v1.core.LessEqOp
import org.jetbrains.exposed.v1.core.LessOp
import org.jetbrains.exposed.v1.core.LikeEscapeOp
import org.jetbrains.exposed.v1.core.LikePattern
import org.jetbrains.exposed.v1.core.LowerCase
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.QueryParameter
import org.jetbrains.exposed.v1.core.SortOrder.ASC
import org.jetbrains.exposed.v1.core.SortOrder.ASC_NULLS_LAST
import org.jetbrains.exposed.v1.core.SortOrder.DESC
import org.jetbrains.exposed.v1.core.SortOrder.DESC_NULLS_FIRST
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.compoundOr
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.core.not
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.core.stringParam
import org.jetbrains.exposed.v1.core.transactions.withThreadLocalTransaction
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transactionManager
import org.jetbrains.exposed.v1.jdbc.update
import java.sql.Connection
import java.sql.SQLException
import java.time.Duration
import kotlin.reflect.KClass

/**
 * Document storage in a SQL database through Exposed.
 */
fun ExposedDocumentStorage(
    db: Database,
    json: AutoMarshallingJson<*>,
    database: SqlDatabase,
    events: Events,
    retryPolicy: RetryPolicy = increasingBackoff(Duration.ofMillis(50)).withAdditiveJitter().maxAttempts(5),
): DocumentStorage {
    val dialect = DocumentDialect(database.documents)
    return ExposedStorage(
        locks = database.locks({ db.jdbcConnection() }, events),
        writes = ExposedTransactor(db, json, retryPolicy, database, dialect, Access.Write, events),
        reads = ExposedTransactor(db, json, retryPolicy, database, dialect, Access.Read, events),
    )
}

private fun Database.jdbcConnection(): Connection {
    val connection = connector().connection
    check(connection is Connection) { "Expected a JDBC connection but got $connection" }
    return connection
}

private fun interface Claim {
    fun claim(tx: JdbcTransaction, tenant: TenantId, key: LockKey?)
}

private val AnyTenant = Claim { _, _, _ -> }

private class OneTenant(private val database: SqlDatabase) : Claim {
    private var owner: TenantId? = null

    override fun claim(tx: JdbcTransaction, tenant: TenantId, key: LockKey?) {
        check(owner == null || owner == tenant) { "A write belongs to one tenant: it has $owner, so it can't also write $tenant" }
        owner = tenant
        database.lock(tx.jdbc(), tenant, key)
    }
}

private enum class Access(val readOnly: Boolean) {
    Read(readOnly = true) {
        override fun isolation(database: SqlDatabase) = database.readIsolation
        override fun claim(database: SqlDatabase) = AnyTenant
    },
    Write(readOnly = false) {
        override fun isolation(database: SqlDatabase) = database.writeIsolation
        override fun claim(database: SqlDatabase): Claim = OneTenant(database)
    };

    abstract fun isolation(database: SqlDatabase): Isolation
    abstract fun claim(database: SqlDatabase): Claim
}

private class ExposedStorage(override val locks: Locks, private val writes: ExposedTransactor, private val reads: ExposedTransactor) : DocumentStorage {
    override fun <R> write(work: (Tenants) -> R) = writes.perform { tenants -> tenants.bound { work(tenants) } }
    override fun <R> read(work: (Tenants) -> R) = reads.perform { tenants -> tenants.bound { work(tenants) } }
}

private class ExposedTransactor(
    private val db: Database,
    private val json: AutoMarshalling,
    private val retryPolicy: RetryPolicy,
    private val database: SqlDatabase,
    private val dialect: DocumentDialect,
    private val access: Access,
    private val events: Events,
) : Transactor<JdbcTransaction, ExposedTenants>() {
    override fun createResource() = db.transactionManager.newTransaction(access.isolation(database).jdbc, access.readOnly, null)
    override fun configureResource(resource: JdbcTransaction) = Unit
    override fun destroyResource(resource: JdbcTransaction) = resource.bound { database.release(resource.jdbc(), events, resource::close) }

    override fun createApi(resource: JdbcTransaction) = ExposedTenants(resource, json, database, dialect, access.claim(database))
    override fun startTransaction(resource: JdbcTransaction) = Unit
    override fun commitTransaction(resource: JdbcTransaction) = resource.commit()
    override fun rollbackTransaction(resource: JdbcTransaction) = resource.rollback()
    override fun canRetry(e: Exception) = e is SQLException && database.retryable(e.sqlState)
    override fun retryBackoff(attempt: Int) = retryPolicy(attempt)
}

private class ExposedTenants(
    private val tx: JdbcTransaction,
    private val json: AutoMarshalling,
    private val database: SqlDatabase,
    private val dialect: DocumentDialect,
    private val claim: Claim,
) : Tenants {
    fun <R> bound(work: () -> R): R = tx.bound(work)

    override fun tables(tenant: TenantId, key: LockKey?): Tables {
        claim.claim(tx, tenant, key)
        return ExposedTables(tx, json, tenant, database, dialect)
    }

    override fun <T> having(name: TableName, where: Where<T>): Set<TenantId> {
        val docs = dialect.schema(name)
        return docs.select(docs.tenant)
            .where(where.toOp(Op.TRUE, docs, json, dialect))
            .withDistinct()
            .map { TenantId.of(it[docs.tenant]) }
            .toSet()
    }
}

private class ExposedTables(
    private val resource: JdbcTransaction,
    private val json: AutoMarshalling,
    private val tenant: TenantId,
    private val database: SqlDatabase,
    private val dialect: DocumentDialect,
) : SqlTables {
    override fun <ID : Value<*>, T : Identified<ID>> invoke(name: TableName, type: KClass<T>): Table<ID, T> =
        TenantDocumentTable(json, dialect, dialect.schema(name), tenant.value, type)

    override fun <R> sql(block: (TenantConnection) -> R): R {
        val connection = resource.jdbc()
        database.bind(connection, tenant)
        return block(TenantConnection(tenant, connection))
    }
}

private class TenantDocumentTable<ID : Value<*>, T : Identified<ID>>(
    private val json: AutoMarshalling,
    private val dialect: DocumentDialect,
    private val docs: DocumentSchema,
    private val owner: String,
    private val rowType: KClass<T>,
) : Table<ID, T> {

    private fun ownedRows() = docs.tenant eq owner

    private fun row(id: ID) = ownedRows() and (docs.id eq id.value.toString())

    override fun page(where: Where<T>, order: Order<T>, after: Cursor?, limit: Int?): Rows<T> {
        order.checkPage(after, limit)
        val filtered = filtered(where)
        if (order is Order.By) {
            val sort = if (order.descending) DESC_NULLS_FIRST else ASC_NULLS_LAST
            val query = docs.selectAll().where(filtered).orderBy(dialect.sorted(docs.doc, listOf(order.field.name), order.type) to sort, docs.seq to ASC)
            return Rows((if (limit == null) query else query.limit(limit)).map { json.asA(it[docs.doc], rowType) }, null)
        }
        val bounded = when {
            after == null -> filtered
            order == Order.Newest -> filtered and (docs.seq less after.value)
            else -> filtered and (docs.seq greater after.value)
        }
        val query = docs.selectAll().where(bounded).orderBy(docs.seq, if (order == Order.Newest) DESC else ASC)
        val rows = (if (limit == null) query else query.limit(limit + 1)).toList()
        return pageOf(rows, limit, { it[docs.seq] }) { json.asA(it[docs.doc], rowType) }
    }

    override fun count(where: Where<T>) = docs.selectAll().where(filtered(where)).count().toInt()

    private fun filtered(where: Where<T>) = where.toOp(ownedRows(), docs, json, dialect)

    override fun get(id: ID) = docs.selectAll().where(row(id)).singleOrNull()?.let { json.asA(it[docs.doc], rowType) }

    override fun insert(row: T) {
        docs.insert {
            it[docs.tenant] = owner
            it[docs.id] = row.id.value.toString()
            it[docs.doc] = dialect.document(json.asFormatString(row))
        }
    }

    override fun update(id: ID, change: (T) -> T) {
        val current = get(id) ?: return
        val changed = change(current).sameId(id)
        docs.update({ row(id) }) { it[docs.doc] = dialect.document(json.asFormatString(changed)) }
    }

    override fun delete(id: ID) {
        docs.deleteWhere { row(id) }
    }
}

private fun <T> Clause<T>.toOp(docs: DocumentSchema, json: AutoMarshalling, dialect: DocumentDialect): Op<Boolean> = when (this) {
    is Among -> toOp(docs, json, dialect)
    is Containing -> toOp(docs, dialect)
    is Range -> toOp(docs, json, dialect)
    is AnyOf -> options.map { it.toOp(Op.TRUE, docs, json, dialect) }.compoundOr()
}

private fun <T> Where<T>.toOp(start: Op<Boolean>, docs: DocumentSchema, json: AutoMarshalling, dialect: DocumentDialect): Op<Boolean> =
    clauses.fold(start) { conditions, clause -> conditions and clause.toOp(docs, json, dialect) }

private fun <T> Range<T>.toOp(docs: DocumentSchema, json: AutoMarshalling, dialect: DocumentDialect): Op<Boolean> {
    val field = dialect.sorted(docs.doc, path, type)
    val limit = dialect.bound(json.asFormatString(bound), bound, type)
    val compared = when {
        above && inclusive -> GreaterEqOp(field, limit)
        above -> GreaterOp(field, limit)
        inclusive -> LessEqOp(field, limit)
        else -> LessOp(field, limit)
    }
    return compared and not(IsNullOp(dialect.text(docs.doc, path)))
}

private fun <T> Containing<T>.toOp(docs: DocumentSchema, dialect: DocumentDialect): Op<Boolean> {
    val literal = LikePattern.ofLiteral(text)
    val pattern = LikePattern("%", literal.escapeChar) + literal + "%"
    return LikeEscapeOp(LowerCase(dialect.text(docs.doc, field.path)), LowerCase(stringParam(pattern.pattern)), true, pattern.escapeChar)
}

private fun <T> Among<T>.toOp(docs: DocumentSchema, json: AutoMarshalling, dialect: DocumentDialect): Op<Boolean> {
    val missing = IsNullOp(dialect.text(docs.doc, field.path))
    val value = dialect.value(docs.doc, field.path)
    val matching = if (values.isEmpty()) Op.FALSE else values.map { if (it == null) missing else EqOp(value, dialect.document(json.asFormatString(it))) }.compoundOr()
    return when {
        !negated -> matching
        null in values -> not(matching)
        else -> not(matching) or missing
    }
}

@OptIn(InternalApi::class)
private fun <R> JdbcTransaction.bound(block: () -> R): R = withThreadLocalTransaction(this, block)

private fun JdbcTransaction.jdbc(): Connection {
    val connection = connection.connection
    check(connection is Connection) { "Expected a JDBC connection but got $connection" }
    return connection
}
