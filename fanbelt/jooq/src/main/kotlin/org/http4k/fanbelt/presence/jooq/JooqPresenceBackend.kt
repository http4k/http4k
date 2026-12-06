package org.http4k.fanbelt.presence.jooq

import org.http4k.fanbelt.bus.Topic
import org.http4k.fanbelt.presence.PresenceBackend
import org.http4k.fanbelt.presence.PresenceConnection
import org.http4k.fanbelt.presence.PresenceMember
import org.http4k.fanbelt.store.TableName
import org.http4k.fanbelt.store.jooq.HeldConnections
import org.jooq.DSLContext
import org.jooq.SQLDialect
import org.jooq.impl.DSL
import org.jooq.impl.SQLDataType
import org.jooq.tools.jdbc.JDBCUtils
import java.time.Instant
import javax.sql.DataSource

/**
 * Presence in a SQL table through jOOQ, shared by every node. Over the data source of a jOOQ storage, it joins a storage block's transaction. Create its table with the SQL database's schema, such as `PostgresSchema.presence()`.
 */
class JooqPresenceBackend(
    private val dataSource: DataSource,
    name: TableName = TableName.of("fanbelt_presence"),
) : PresenceBackend {
    private val table = DSL.table(DSL.unquotedName(name.value))
    private val key = DSL.field(DSL.quotedName("key"), SQLDataType.VARCHAR)
    private val connection = DSL.field(DSL.quotedName("connection"), SQLDataType.VARCHAR)
    private val who = DSL.field(DSL.quotedName("who"), SQLDataType.VARCHAR)
    private val expiresAt = DSL.field(DSL.quotedName("expires_at"), SQLDataType.BIGINT)
    private val value = DSL.field(DSL.quotedName("value"), SQLDataType.VARCHAR)
    private val stored = DSL.field(DSL.name(DSL.unquotedName(name.value), DSL.quotedName("value")), SQLDataType.VARCHAR)

    override fun join(connections: List<PresenceConnection>, expiresAt: Instant) {
        if (connections.isEmpty()) return
        val ordered = connections.sortedWith(compareBy({ it.topic.value }, { it.id.toString() }))
        transaction { dsl ->
            val carried = dsl.select(key, who, DSL.max(value)).from(table)
                .where(DSL.row(key, who).`in`(ordered.map { DSL.row(it.topic.value, it.member.value) }.distinct()))
                .groupBy(key, who)
                .associate { (it.value1() to it.value2()) to it.value3() }
            ordered
                .fold(dsl.insertInto(table, key, connection, who, this.expiresAt, value)) { insert, joining ->
                    insert.values(joining.topic.value, joining.id.toString(), joining.member.value, expiresAt.toEpochMilli(), carried[joining.topic.value to joining.member.value])
                }
                .onConflict(key, connection).doUpdate()
                .set(who, DSL.excluded(who))
                .set(this.expiresAt, DSL.excluded(this.expiresAt))
                .set(value, DSL.coalesce(stored, DSL.excluded(value)))
                .execute()
        }
    }

    override fun leave(connection: PresenceConnection, now: Instant) {
        transaction { it.deleteFrom(table).where(key.eq(connection.topic.value)).and(this.connection.eq(connection.id.toString())).execute() }
    }

    override fun set(topic: Topic, member: PresenceMember, value: String, now: Instant) =
        transaction { it.update(table).set(this.value, value).where(live(topic, now)).and(who.eq(member.value)).execute() } > 0

    override fun present(topic: Topic, now: Instant) = present(setOf(topic), now).getValue(topic)

    override fun present(topics: Set<Topic>, now: Instant) = transaction { dsl ->
        val carried = DSL.max(value)
        val found = dsl.select(key, who, carried).from(table)
            .where(key.`in`(topics.map(Topic::value))).and(unexpired(now))
            .groupBy(key, who)
            .fetch()
            .groupBy({ Topic.of(it.value1()) }, { PresenceMember.of(it.value2()) to it.value3() })
        topics.associateWith { found[it].orEmpty().toMap() }
    }

    override fun sweep(now: Instant) = transaction { dsl ->
        val millis = now.toEpochMilli()
        dsl.select(key).from(table).where(expiresAt.le(millis)).fetch(key).map(Topic::of).toSet()
            .also { dsl.deleteFrom(table).where(expiresAt.le(millis)).execute() }
    }

    private fun live(topic: Topic, now: Instant) = key.eq(topic.value).and(unexpired(now))

    private fun unexpired(now: Instant) = expiresAt.gt(now.toEpochMilli())

    private fun <R> transaction(work: (DSLContext) -> R): R =
        HeldConnections[dataSource]?.let { work(DSL.using(it, JDBCUtils.dialect(it))) }
            ?: dataSource.connection.use { connection -> DSL.using(connection, JDBCUtils.dialect(connection)).transactionResult { configuration -> work(configuration.dsl()) } }
}
