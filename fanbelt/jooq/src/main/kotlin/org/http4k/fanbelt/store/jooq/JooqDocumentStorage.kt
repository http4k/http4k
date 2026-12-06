package org.http4k.fanbelt.store.jooq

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
import org.jooq.Condition
import org.jooq.DSLContext
import org.jooq.exception.DataAccessException
import org.jooq.impl.DSL
import org.jooq.impl.SQLDataType
import org.jooq.tools.jdbc.JDBCUtils
import java.sql.Connection
import java.sql.SQLException
import java.time.Duration
import javax.sql.DataSource
import kotlin.reflect.KClass

/**
 * Document storage in a SQL database through jOOQ.
 */
fun JooqDocumentStorage(
    dataSource: DataSource,
    json: AutoMarshallingJson<*>,
    database: SqlDatabase,
    events: Events,
    retryPolicy: RetryPolicy = increasingBackoff(Duration.ofMillis(50)).withAdditiveJitter().maxAttempts(5),
): DocumentStorage {
    val dialect = DocumentDialect(database.documents)
    return JooqStorage(
        locks = database.locks(dataSource::getConnection, events),
        writes = JooqTransactor(dataSource, json, retryPolicy, database, dialect, Access.Write, events),
        reads = JooqTransactor(dataSource, json, retryPolicy, database, dialect, Access.Read, events),
    )
}

private fun interface Claim {
    fun claim(connection: Connection, tenant: TenantId, key: LockKey?)
}

private val AnyTenant = Claim { _, _, _ -> }

private class OneTenant(private val database: SqlDatabase) : Claim {
    private var owner: TenantId? = null

    override fun claim(connection: Connection, tenant: TenantId, key: LockKey?) {
        check(owner == null || owner == tenant) { "A write belongs to one tenant: it has $owner, so it can't also write $tenant" }
        owner = tenant
        database.lock(connection, tenant, key)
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
    private val access: Access,
    private val events: Events,
) : Transactor<Connection, JooqTenants>() {
    override fun createResource(): Connection = dataSource.connection

    override fun configureResource(resource: Connection) {
        resource.autoCommit = false
        resource.transactionIsolation = access.isolation(database).jdbc
        resource.isReadOnly = access.readOnly
    }

    override fun destroyResource(resource: Connection) = database.release(resource, events, resource::close)

    override fun createApi(resource: Connection) = JooqTenants(dataSource, resource, DSL.using(resource, JDBCUtils.dialect(resource)), json, database, dialect, access.claim(database))
    override fun startTransaction(resource: Connection) = Unit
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
    val doc = DSL.field(DSL.unquotedName("doc"), SQLDataType.VARCHAR)
}

private class JooqTenants(
    private val dataSource: DataSource,
    private val connection: Connection,
    private val dsl: DSLContext,
    private val json: AutoMarshalling,
    private val database: SqlDatabase,
    private val dialect: DocumentDialect,
    private val claim: Claim,
) : Tenants {
    fun <R> held(work: () -> R): R = HeldConnections.holding(dataSource, connection, work)

    override fun tables(tenant: TenantId, key: LockKey?): Tables {
        claim.claim(connection, tenant, key)
        return JooqTables(connection, dsl, json, tenant, database, dialect)
    }

    override fun <T> having(name: TableName, where: Where<T>): Set<TenantId> {
        val docs = Documents(name)
        return dsl.selectDistinct(docs.tenant).from(docs.table)
            .where(where.toCondition(DSL.noCondition(), json, dialect))
            .fetch(docs.tenant)
            .map(TenantId::of)
            .toSet()
    }
}

private class JooqTables(
    private val connection: Connection,
    private val dsl: DSLContext,
    private val json: AutoMarshalling,
    private val tenant: TenantId,
    private val database: SqlDatabase,
    private val dialect: DocumentDialect,
) : SqlTables {
    override fun <ID : Value<*>, T : Identified<ID>> invoke(name: TableName, type: KClass<T>): Table<ID, T> =
        TenantDocumentTable(dsl, json, dialect, Documents(name), tenant.value, type)

    override fun <R> sql(block: (TenantConnection) -> R): R {
        database.bind(connection, tenant)
        return block(TenantConnection(tenant, connection))
    }
}

private class TenantDocumentTable<ID : Value<*>, T : Identified<ID>>(
    private val dsl: DSLContext,
    private val json: AutoMarshalling,
    private val dialect: DocumentDialect,
    private val docs: Documents,
    private val owner: String,
    private val rowType: KClass<T>,
) : Table<ID, T> {

    private fun ownedRows() = docs.tenant.eq(owner)

    private fun row(id: ID) = ownedRows().and(docs.id.eq(id.value.toString()))

    private fun filtered(where: Where<T>) = where.toCondition(ownedRows(), json, dialect)

    override fun page(where: Where<T>, order: Order<T>, after: Cursor?, limit: Int?): Rows<T> {
        order.checkPage(after, limit)
        val filtered = filtered(where)
        if (order is Order.By) {
            val field = dialect.sorted(listOf(order.field.name), order.type)
            val query = dsl.select(docs.doc).from(docs.table).where(filtered)
                .orderBy(if (order.descending) field.desc().nullsFirst() else field.asc().nullsLast(), docs.seq.asc())
            return Rows((if (limit == null) query.fetch() else query.limit(limit).fetch()).map { json.asA(it.value1(), rowType) }, null)
        }
        val bounded = when {
            after == null -> filtered
            order == Order.Newest -> filtered.and(docs.seq.lt(after.value))
            else -> filtered.and(docs.seq.gt(after.value))
        }
        val query = dsl.select(docs.seq, docs.doc).from(docs.table).where(bounded)
            .orderBy(if (order == Order.Newest) docs.seq.desc() else docs.seq.asc())
        val rows = if (limit == null) query.fetch() else query.limit(limit + 1).fetch()
        return pageOf(rows, limit, { it.value1() }) { json.asA(it.value2(), rowType) }
    }

    override fun count(where: Where<T>) = dsl.fetchCount(docs.table, filtered(where))

    override fun get(id: ID) = dsl.select(docs.doc).from(docs.table).where(row(id)).fetchOne(docs.doc)?.let { json.asA(it, rowType) }

    override fun insert(row: T) {
        dsl.insertInto(docs.table, docs.tenant, docs.id, docs.doc)
            .values(DSL.`val`(owner), DSL.`val`(row.id.value.toString()), dialect.document(json.asFormatString(row)))
            .execute()
    }

    override fun update(id: ID, change: (T) -> T) {
        val current = get(id) ?: return
        val changed = change(current).sameId(id)
        dsl.update(docs.table).set(docs.doc, dialect.document(json.asFormatString(changed))).where(row(id)).execute()
    }

    override fun delete(id: ID) {
        dsl.deleteFrom(docs.table).where(row(id)).execute()
    }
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
