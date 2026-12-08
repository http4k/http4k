package org.http4k.fanbelt.store.exposed

import dev.forkhandles.tx.RetryPolicy
import dev.forkhandles.tx.Transactor
import org.http4k.events.Events
import org.http4k.fanbelt.store.Among
import org.http4k.fanbelt.store.AnyOf
import org.http4k.fanbelt.store.Clause
import org.http4k.fanbelt.store.Containing
import org.http4k.fanbelt.store.DocumentStorage
import org.http4k.fanbelt.store.Locks
import org.http4k.fanbelt.store.Order
import org.http4k.fanbelt.store.Range
import org.http4k.fanbelt.store.SqlAccess
import org.http4k.fanbelt.store.SqlDatabase
import org.http4k.fanbelt.store.SqlDocuments
import org.http4k.fanbelt.store.SqlTenants
import org.http4k.fanbelt.store.Tenants
import org.http4k.fanbelt.store.Where
import org.http4k.fanbelt.store.release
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

/**
 * Document storage in a SQL database through Exposed.
 */
fun ExposedDocumentStorage(
    db: Database,
    json: AutoMarshallingJson<*>,
    database: SqlDatabase,
    events: Events,
    retryPolicy: RetryPolicy = SqlDatabase.RETRY,
): DocumentStorage {
    val dialect = DocumentDialect(database.documents)
    return ExposedStorage(
        locks = database.locks({ db.jdbcConnection() }, events),
        writes = ExposedTransactor(db, json, retryPolicy, database, dialect, SqlAccess.Write, events),
        reads = ExposedTransactor(db, json, retryPolicy, database, dialect, SqlAccess.Read, events),
    )
}

private fun Database.jdbcConnection() = connector().connection.asJdbc()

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
    private val access: SqlAccess,
    private val events: Events,
) : Transactor<JdbcTransaction, ExposedTenants>() {
    // -1 is Exposed's "not set": it leaves the connection as the pool gave it, without looking up the data source's default; begin sets the transaction's own.
    override fun createResource() = db.transactionManager.newTransaction(-1, false, null)
    override fun configureResource(resource: JdbcTransaction) = Unit
    override fun destroyResource(resource: JdbcTransaction) = resource.bound { database.release(resource.jdbc(), events, resource::close) }

    override fun createApi(resource: JdbcTransaction) = ExposedTenants(
        resource,
        SqlTenants(json, database, access, resource::jdbc) { ExposedDocuments(json, dialect, dialect.schema(it)) },
    )

    // SqlTenants.attempt begins each attempt's transaction, so a keyed write can lock before it begins.
    override fun startTransaction(resource: JdbcTransaction) = Unit
    override fun commitTransaction(resource: JdbcTransaction) = resource.commit()
    override fun rollbackTransaction(resource: JdbcTransaction) = resource.rollback()
    override fun canRetry(e: Exception) = e is SQLException && database.retryable(e.sqlState)
    override fun retryBackoff(attempt: Int) = retryPolicy(attempt)
}

private class ExposedTenants(private val tx: JdbcTransaction, private val tenants: SqlTenants) : Tenants by tenants {
    fun <R> bound(work: () -> R): R = tx.bound { tenants.attempt(work) }
}

private class ExposedDocuments(private val json: AutoMarshalling, private val dialect: DocumentDialect, private val docs: DocumentSchema) : SqlDocuments {
    override fun get(tenant: TenantId, id: String) = docs.select(docs.doc).where(row(tenant, id)).singleOrNull()?.get(docs.doc)

    override fun insert(tenant: TenantId, id: String, document: String) {
        docs.insert {
            it[docs.tenant] = tenant.value
            it[docs.id] = id
            it[docs.doc] = dialect.document(document)
        }
    }

    override fun update(tenant: TenantId, id: String, document: String) {
        val row = row(tenant, id)
        docs.update({ row }) { it[docs.doc] = dialect.document(document) }
    }

    override fun delete(tenant: TenantId, id: String) {
        val row = row(tenant, id)
        docs.deleteWhere { row }
    }

    override fun <T> count(tenant: TenantId?, where: Where<T>) = docs.selectAll().where(filtered(tenant, where)).count().toInt()

    override fun <T> inOrder(tenant: TenantId?, where: Where<T>, after: Long?, newest: Boolean, limit: Int?): List<Pair<Long, String>> {
        val filtered = filtered(tenant, where)
        val bounded = when {
            after == null -> filtered
            newest -> filtered and (docs.seq less after)
            else -> filtered and (docs.seq greater after)
        }
        val query = docs.select(docs.seq, docs.doc).where(bounded).orderBy(docs.seq, if (newest) DESC else ASC)
        return (if (limit == null) query else query.limit(limit)).map { it[docs.seq] to it[docs.doc] }
    }

    override fun <T> sorted(tenant: TenantId?, where: Where<T>, order: Order.By<T>, limit: Int?): List<String> {
        val sort = if (order.descending) DESC_NULLS_FIRST else ASC_NULLS_LAST
        val query = docs.select(docs.doc).where(filtered(tenant, where))
            .orderBy(dialect.sorted(docs.doc, listOf(order.field.name), order.type) to sort, docs.seq to ASC)
        return (if (limit == null) query else query.limit(limit)).map { it[docs.doc] }
    }

    override fun <T> owners(tenant: TenantId?, where: Where<T>) =
        docs.select(docs.tenant).where(filtered(tenant, where)).withDistinct().map { TenantId.of(it[docs.tenant]) }

    override fun <T> delete(tenant: TenantId?, where: Where<T>) {
        val filtered = filtered(tenant, where)
        docs.deleteWhere { filtered }
    }

    private fun row(tenant: TenantId, id: String) = (docs.tenant eq tenant.value) and (docs.id eq id)

    private fun <T> filtered(tenant: TenantId?, where: Where<T>) = where.toOp(tenant?.let { docs.tenant eq it.value } ?: Op.TRUE, docs, json, dialect)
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

private fun JdbcTransaction.jdbc() = connection.connection.asJdbc()

private fun Any.asJdbc() = this as? Connection ?: error("Expected a JDBC connection but got $this")
