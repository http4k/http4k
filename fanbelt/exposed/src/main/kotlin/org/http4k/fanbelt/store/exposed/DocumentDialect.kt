package org.http4k.fanbelt.store.exposed

import org.http4k.fanbelt.store.DocumentSql
import org.http4k.fanbelt.store.TableName
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.Expression
import org.jetbrains.exposed.v1.core.QueryBuilder
import org.jetbrains.exposed.v1.core.QueryParameter
import org.jetbrains.exposed.v1.core.TextColumnType
import java.util.concurrent.ConcurrentHashMap

/**
 * A database's document SQL, as Exposed expressions.
 */
internal class DocumentDialect(private val sql: DocumentSql) {
    private val schemas = ConcurrentHashMap<TableName, DocumentSchema>()

    fun schema(name: TableName): DocumentSchema = schemas.computeIfAbsent(name) { DocumentSchema(it, { long(it).autoIncrement() }, { text(it) }) }

    fun text(doc: Column<String>, path: List<String>) = template(sql.text(path), doc)

    fun value(doc: Column<String>, path: List<String>) = template(sql.value(path), doc)

    fun sorted(doc: Column<String>, path: List<String>, type: Class<*>) = comparable(type, text(doc, path)) ?: value(doc, path)

    fun bound(json: String, value: Any, type: Class<*>) = comparable(type, QueryParameter(value.toString(), TextColumnType())) ?: document(json)

    fun document(json: String) = template(sql.json, QueryParameter(json, TextColumnType()))

    private fun comparable(type: Class<*>, text: Expression<*>) = sql.comparable(type)?.let { template(it, text) }
}

private val placeholder = Regex("""\{(\d+)}""")

private fun template(sql: String, vararg args: Expression<*>): Expression<String> {
    val texts = placeholder.split(sql)
    val expressions = placeholder.findAll(sql).map { args[it.groupValues[1].toInt()] }.toList()
    return Sql(*(texts.zip(expressions) { text, expression -> listOf(text, expression) }.flatten() + texts.last()).toTypedArray())
}

/**
 * A raw SQL expression built from text and other expressions.
 */
internal class Sql(private vararg val parts: Any) : Expression<String>() {
    override fun toQueryBuilder(queryBuilder: QueryBuilder) = parts.forEach {
        when (it) {
            is Expression<*> -> queryBuilder.append(it)
            else -> queryBuilder.append(it.toString())
        }
    }
}
