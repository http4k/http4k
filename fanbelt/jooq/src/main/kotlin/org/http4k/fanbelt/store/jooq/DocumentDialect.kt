package org.http4k.fanbelt.store.jooq

import org.http4k.fanbelt.store.DocumentSql
import org.jooq.Field
import org.jooq.impl.DSL
import org.jooq.impl.SQLDataType

/**
 * A database's document SQL, as jOOQ fields.
 */
internal class DocumentDialect(private val sql: DocumentSql) {
    fun text(path: List<String>): Field<String> = DSL.field(sql.text(path), SQLDataType.VARCHAR, docColumn)

    fun value(path: List<String>): Field<Any> = DSL.field(sql.value(path), Any::class.java, docColumn)

    fun sorted(path: List<String>, type: Class<*>) = comparable(type, text(path)) ?: value(path)

    fun bound(json: String, value: Any, type: Class<*>) = comparable(type, DSL.`val`(value.toString())) ?: DSL.field(sql.json, Any::class.java, DSL.`val`(json))

    fun document(json: String): Field<String> = DSL.field(sql.json, SQLDataType.VARCHAR, DSL.`val`(json))

    private fun comparable(type: Class<*>, text: Field<String>): Field<Any>? = sql.comparable(type)?.let { DSL.field(it, Any::class.java, text) }
}

/**
 * The `doc` column every document table has.
 */
internal val docColumn: Field<String> = DSL.field(DSL.unquotedName("doc"), SQLDataType.VARCHAR)
