package org.http4k.fanbelt.store.exposed

import org.http4k.fanbelt.store.TableName
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.Expression
import org.jetbrains.exposed.v1.core.QueryParameter
import org.jetbrains.exposed.v1.core.TextColumnType
import org.jetbrains.exposed.v1.json.jsonb
import java.time.Instant
import java.time.OffsetDateTime
import java.util.concurrent.ConcurrentHashMap

internal object PostgresDialect : DocumentDialect {
    private val schemas = ConcurrentHashMap<TableName, DocumentSchema>()

    override fun schema(name: TableName): DocumentSchema = schemas.computeIfAbsent(name) { DocumentSchema(it, { long(it).autoIncrement() }, { column -> jsonb<String>(column, { it }, { it }) }) }

    override fun text(doc: Column<String>, path: List<String>) = Sql("(", doc, path.dropLast(1).joinToString("") { " -> ${literal(it)}" }, " ->> ${literal(path.last())})")

    override fun value(doc: Column<String>, path: List<String>) = Sql("(", doc, path.joinToString("") { " -> ${literal(it)}" }, ")")

    override fun sorted(doc: Column<String>, path: List<String>, type: Class<*>) = comparable(type, text(doc, path)) ?: value(doc, path)

    override fun bound(doc: Column<String>, json: String, value: Any, type: Class<*>) =
        comparable(type, QueryParameter(value.toString(), TextColumnType())) ?: Sql(QueryParameter(json, doc.columnType))

    private fun literal(segment: String) = "'${segment.replace("'", "''")}'"

    private fun comparable(type: Class<*>, text: Expression<*>) = when (type) {
        Instant::class.java, OffsetDateTime::class.java -> Sql("CAST(", text, " AS timestamptz)")
        String::class.java -> Sql("(", text, ") COLLATE \"C\"")
        else -> null
    }
}
