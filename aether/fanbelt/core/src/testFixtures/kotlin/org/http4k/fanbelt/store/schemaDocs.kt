package org.http4k.fanbelt.store

import java.io.File

fun reference() = File("../docs/reference.md").readText()

fun sqlBlock(vararg parts: Pair<String, List<String>>) =
    "```sql\n" + parts.joinToString("\n\n") { (comment, statements) -> "-- $comment\n" + statements.joinToString("\n") { "$it;" } } + "\n```"
