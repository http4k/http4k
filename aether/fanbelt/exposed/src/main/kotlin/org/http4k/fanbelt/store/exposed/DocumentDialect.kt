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

    fun schema(name: TableName): DocumentSchema = schemas.computeIfAbsent(name, ::DocumentSchema)

    fun text(doc: Column<String>, path: List<String>) = template(sql.text(path), doc)

    fun value(doc: Column<String>, path: List<String>) = template(sql.value(path), doc)

    fun sorted(doc: Column<String>, path: List<String>, type: Class<*>) = comparable(type, text(doc, path)) ?: value(doc, path)

    fun bound(json: String, value: Any, type: Class<*>) = comparable(type, QueryParameter(value.toString(), TextColumnType())) ?: document(json)

    fun document(json: String) = template(sql.json, QueryParameter(json, TextColumnType()))

    private fun comparable(type: Class<*>, text: Expression<*>) = sql.comparable(type)?.let { template(it, text) }
}

private val placeholder = Regex("""\{(\d+)}""")

private fun template(sql: String, vararg args: Expression<*>): Expression<String> = Sql(sql, args.toList())

/**
 * A raw SQL template whose `{n}` placeholders are filled with other expressions.
 */
internal class Sql(template: String, args: List<Expression<*>>) : Expression<String>() {
    private val texts = placeholder.split(template)
    private val expressions = placeholder.findAll(template).map { args[it.groupValues[1].toInt()] }.toList()

    override fun toQueryBuilder(queryBuilder: QueryBuilder) = texts.forEachIndexed { index, text ->
        queryBuilder.append(text)
        expressions.getOrNull(index)?.let(queryBuilder::append)
    }
}
