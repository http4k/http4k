package org.http4k.fanbelt.store.jooq

import org.jooq.Field
import org.jooq.impl.DSL
import org.jooq.impl.SQLDataType
import java.time.Instant
import java.time.OffsetDateTime

/**
 * How document storage writes JSON paths in one database's SQL.
 */
internal interface DocumentDialect {
    fun text(path: List<String>): Field<String>
    fun value(path: List<String>): Field<Any>
    fun sorted(path: List<String>, type: Class<*>): Field<Any>
    fun bound(json: String, value: Any, type: Class<*>): Field<Any>
    fun document(json: String): Field<String>
}

internal object PostgresDialect : DocumentDialect {
    override fun text(path: List<String>) = DSL.field("(doc${path.dropLast(1).joinToString("") { " -> ${literal(it)}" }} ->> ${literal(path.last())})", SQLDataType.VARCHAR)

    override fun value(path: List<String>) = DSL.field("(doc${path.joinToString("") { " -> ${literal(it)}" }})", Any::class.java)

    override fun sorted(path: List<String>, type: Class<*>) = comparable(type, text(path)) ?: value(path)

    override fun bound(json: String, value: Any, type: Class<*>) = comparable(type, DSL.`val`(value.toString())) ?: DSL.field("CAST({0} AS jsonb)", Any::class.java, DSL.`val`(json))

    override fun document(json: String) = DSL.field("CAST({0} AS jsonb)", SQLDataType.VARCHAR, DSL.`val`(json))

    private fun literal(segment: String) = "'${segment.replace("'", "''")}'"

    private fun comparable(type: Class<*>, text: Field<String>): Field<Any>? = when (type) {
        Instant::class.java, OffsetDateTime::class.java -> DSL.field("CAST({0} AS timestamptz)", Any::class.java, text)
        String::class.java -> DSL.field("({0}) COLLATE \"C\"", Any::class.java, text)
        else -> null
    }
}
