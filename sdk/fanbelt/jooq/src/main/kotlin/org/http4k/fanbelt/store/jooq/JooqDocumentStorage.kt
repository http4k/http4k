package org.http4k.fanbelt.store.jooq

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
import org.http4k.fanbelt.store.TableName
import org.http4k.fanbelt.store.Tenants
import org.http4k.fanbelt.store.Where
import org.http4k.fanbelt.store.release
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.format.AutoMarshalling
import org.http4k.format.AutoMarshallingJson
import org.jooq.Condition
import org.jooq.DSLContext
import org.jooq.exception.DataAccessException
import org.jooq.impl.DSL
import org.jooq.impl.SQLDataType
import java.sql.Connection
import java.sql.SQLException
import javax.sql.DataSource

/**
 * Document storage in a SQL database through jOOQ.
 */
fun JooqDocumentStorage(
    dataSource: DataSource,
    json: AutoMarshallingJson<*>,
    database: SqlDatabase,
    events: Events,
    retryPolicy: RetryPolicy = SqlDatabase.RETRY,
): DocumentStorage {
    val dialect = DocumentDialect(database.documents)
    return JooqStorage(
        locks = database.locks(dataSource::getConnection, events),
        writes = JooqTransactor(dataSource, json, retryPolicy, database, dialect, SqlAccess.Write, events),
        reads = JooqTransactor(dataSource, json, retryPolicy, database, dialect, SqlAccess.Read, events),
    )
}

private class JooqStorage(override val locks: Locks, private val writes: JooqTransactor, private val reads: JooqTransactor) : DocumentStorage {
    override fun <R> write(work: (Tenants) -> R) = writes.perform { tenants -> tenants.held { work(tenants) } }
    override fun <R> read(work: (Tenants) -> R) = reads.perform { tenants -> tenants.held { work(tenants) } }
}

private class JooqTransactor(
    private val dataSource: DataSource,
    private val json: AutoMarshalling,
    private val retryPolicy: RetryPolicy,
    private val database: SqlDatabase,
    private val dialect: DocumentDialect,
    private val access: SqlAccess,
    private val events: Events,
) : Transactor<Connection, JooqTenants>() {
    override fun createResource(): Connection = dataSource.connection

    override fun configureResource(resource: Connection) {
        resource.autoCommit = false
    }

    override fun destroyResource(resource: Connection) = database.release(resource, events, resource::close)

    override fun createApi(resource: Connection): JooqTenants {
        val dsl = resource.dsl()
        return JooqTenants(dataSource, resource, SqlTenants(json, database, access.claim(database) { resource }, { resource }) { JooqDocuments(dsl, json, dialect, Documents(it)) })
    }
    override fun startTransaction(resource: Connection) = access.begin(resource, database)
    override fun commitTransaction(resource: Connection) = resource.commit()
    override fun rollbackTransaction(resource: Connection) = resource.rollback()

    override fun canRetry(e: Exception) = when (e) {
        is DataAccessException -> database.retryable(e.sqlState())
        is SQLException -> database.retryable(e.sqlState)
        else -> false
    }

    override fun retryBackoff(attempt: Int) = retryPolicy(attempt)
}

private class Documents(name: TableName) {
    val table = DSL.table(DSL.unquotedName(name.value))
    val tenant = DSL.field(DSL.unquotedName("tenant"), SQLDataType.VARCHAR)
    val id = DSL.field(DSL.unquotedName("id"), SQLDataType.VARCHAR)
    val seq = DSL.field(DSL.unquotedName("seq"), SQLDataType.BIGINT)
    val doc = docColumn
}

private class JooqTenants(private val dataSource: DataSource, private val connection: Connection, tenants: Tenants) : Tenants by tenants {
    fun <R> held(work: () -> R): R = HeldConnections.holding(dataSource, connection, work)
}

private class JooqDocuments(private val dsl: DSLContext, private val json: AutoMarshalling, private val dialect: DocumentDialect, private val docs: Documents) : SqlDocuments {
    override fun get(tenant: TenantId, id: String) = dsl.select(docs.doc).from(docs.table).where(row(tenant, id)).fetchOne(docs.doc)

    override fun insert(tenant: TenantId, id: String, document: String) {
        dsl.insertInto(docs.table, docs.tenant, docs.id, docs.doc)
            .values(DSL.`val`(tenant.value), DSL.`val`(id), dialect.document(document))
            .execute()
    }

    override fun update(tenant: TenantId, id: String, document: String) {
        dsl.update(docs.table).set(docs.doc, dialect.document(document)).where(row(tenant, id)).execute()
    }

    override fun delete(tenant: TenantId, id: String) {
        dsl.deleteFrom(docs.table).where(row(tenant, id)).execute()
    }

    override fun <T> count(tenant: TenantId?, where: Where<T>) = dsl.fetchCount(docs.table, filtered(tenant, where))

    override fun <T> inOrder(tenant: TenantId?, where: Where<T>, after: Long?, newest: Boolean, limit: Int?): List<Pair<Long, String>> {
        val filtered = filtered(tenant, where)
        val bounded = when {
            after == null -> filtered
            newest -> filtered.and(docs.seq.lt(after))
            else -> filtered.and(docs.seq.gt(after))
        }
        val query = dsl.select(docs.seq, docs.doc).from(docs.table).where(bounded).orderBy(if (newest) docs.seq.desc() else docs.seq.asc())
        return (if (limit == null) query.fetch() else query.limit(limit).fetch()).map { it.value1() to it.value2() }
    }

    override fun <T> sorted(tenant: TenantId?, where: Where<T>, order: Order.By<T>, limit: Int?): List<String> {
        val field = dialect.sorted(listOf(order.field.name), order.type)
        val query = dsl.select(docs.doc).from(docs.table).where(filtered(tenant, where))
            .orderBy(if (order.descending) field.desc().nullsFirst() else field.asc().nullsLast(), docs.seq.asc())
        return (if (limit == null) query.fetch() else query.limit(limit).fetch()).map { it.value1() }
    }

    override fun <T> owners(tenant: TenantId?, where: Where<T>) =
        dsl.selectDistinct(docs.tenant).from(docs.table).where(filtered(tenant, where)).fetch(docs.tenant).map(TenantId::of)

    override fun <T> delete(tenant: TenantId?, where: Where<T>) {
        dsl.deleteFrom(docs.table).where(filtered(tenant, where)).execute()
    }

    private fun row(tenant: TenantId, id: String) = docs.tenant.eq(tenant.value).and(docs.id.eq(id))

    private fun <T> filtered(tenant: TenantId?, where: Where<T>) = where.toCondition(tenant?.let { docs.tenant.eq(it.value) } ?: DSL.noCondition(), json, dialect)
}

private fun <T> Where<T>.toCondition(start: Condition, json: AutoMarshalling, dialect: DocumentDialect): Condition =
    clauses.fold(start) { conditions, clause -> conditions.and(clause.toCondition(json, dialect)) }

private fun <T> Clause<T>.toCondition(json: AutoMarshalling, dialect: DocumentDialect): Condition = when (this) {
    is Among -> toCondition(json, dialect)
    is Containing -> toCondition(dialect)
    is Range -> toCondition(json, dialect)
    is AnyOf -> DSL.or(options.map { it.toCondition(DSL.noCondition(), json, dialect) })
}

private fun <T> Range<T>.toCondition(json: AutoMarshalling, dialect: DocumentDialect): Condition {
    val field = dialect.sorted(path, type)
    val limit = dialect.bound(json.asFormatString(bound), bound, type)
    val compared = when {
        above && inclusive -> field.ge(limit)
        above -> field.gt(limit)
        inclusive -> field.le(limit)
        else -> field.lt(limit)
    }
    return compared.and(dialect.text(path).isNotNull)
}

private fun <T> Containing<T>.toCondition(dialect: DocumentDialect): Condition {
    val escaped = text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
    return DSL.lower(dialect.text(field.path)).like(DSL.lower(DSL.`val`("%$escaped%"))).escape('\\')
}

private fun <T> Among<T>.toCondition(json: AutoMarshalling, dialect: DocumentDialect): Condition {
    val missing = dialect.text(field.path).isNull
    val value = dialect.value(field.path)
    val matching = if (values.isEmpty()) DSL.falseCondition() else DSL.or(values.map { if (it == null) missing else value.eq(dialect.bound(json.asFormatString(it), it, Any::class.java)) })
    return when {
        !negated -> matching
        null in values -> matching.not()
        else -> matching.not().or(missing)
    }
}
