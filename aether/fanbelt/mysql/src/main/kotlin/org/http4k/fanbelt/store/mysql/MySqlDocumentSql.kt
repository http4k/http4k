package org.http4k.fanbelt.store.mysql

import org.http4k.fanbelt.store.DocumentSql

/**
 * Documents in MySQL `JSON`.
 */
object MySqlDocumentSql : DocumentSql {
    override fun text(path: List<String>) = "JSON_UNQUOTE(JSON_EXTRACT({0}, ${jsonPath(path)}))"
    override fun value(path: List<String>) = "JSON_EXTRACT({0}, ${jsonPath(path)})"
    override val json = "CAST({0} AS JSON)"
    override val time = "CAST({0} AS DATETIME(6))"
    override val codePoints = "({0}) COLLATE utf8mb4_bin"

    private fun jsonPath(path: List<String>) = "'\$" + path.joinToString("") { ".\"$it\"" } + "'"
}
