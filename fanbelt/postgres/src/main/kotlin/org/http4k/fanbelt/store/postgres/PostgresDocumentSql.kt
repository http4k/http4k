package org.http4k.fanbelt.store.postgres

import org.http4k.fanbelt.store.DocumentSql

/**
 * Documents in Postgres `jsonb`.
 */
object PostgresDocumentSql : DocumentSql {
    override fun text(path: List<String>) = "({0}${path.dropLast(1).joinToString("") { " -> ${literal(it)}" }} ->> ${literal(path.last())})"
    override fun value(path: List<String>) = "({0}${path.joinToString("") { " -> ${literal(it)}" }})"
    override val json = "CAST({0} AS jsonb)"
    override val time = "CAST({0} AS timestamptz)"
    override val codePoints = "({0}) COLLATE \"C\""

    private fun literal(segment: String) = "'${segment.replace("'", "''")}'"
}
