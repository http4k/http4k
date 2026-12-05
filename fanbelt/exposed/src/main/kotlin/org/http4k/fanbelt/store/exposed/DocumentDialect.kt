package org.http4k.fanbelt.store.exposed

import org.http4k.fanbelt.store.TableName
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.Expression
import org.jetbrains.exposed.v1.core.QueryBuilder

/**
 * How document storage writes JSON paths and their tables in one database's SQL.
 */
internal interface DocumentDialect {
    fun schema(name: TableName): DocumentSchema
    fun text(doc: Column<String>, path: List<String>): Expression<String>
    fun value(doc: Column<String>, path: List<String>): Expression<String>
    fun sorted(doc: Column<String>, path: List<String>, type: Class<*>): Expression<String>
    fun bound(doc: Column<String>, json: String, value: Any, type: Class<*>): Expression<String>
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
