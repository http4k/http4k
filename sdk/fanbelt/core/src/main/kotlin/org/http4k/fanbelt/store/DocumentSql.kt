package org.http4k.fanbelt.store

import java.time.Instant
import java.time.OffsetDateTime

/**
 * How one SQL database reads and writes documents, as SQL templates in which `{0}` stands for an expression the database backend supplies.
 */
interface DocumentSql {
    /** The text at [path] inside the document `{0}`, or NULL when it's missing. */
    fun text(path: List<String>): String

    /** The JSON at [path] inside the document `{0}`. */
    fun value(path: List<String>): String

    /** The JSON text `{0}`, as this database's JSON. */
    val json: String

    /** The text `{0}`, holding a time, compared as a time. */
    val time: String

    /** The text `{0}`, compared by code point. */
    val codePoints: String

    /** The template that compares text of [type] in its own order, or null when its JSON value already compares in order. */
    fun comparable(type: Class<*>): String? = when (type) {
        Instant::class.java, OffsetDateTime::class.java -> time
        String::class.java -> codePoints
        else -> null
    }
}
