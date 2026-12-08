package org.http4k.fanbelt.store

import java.io.File

/**
 * The reference, read from a module's directory, where Gradle runs its tests.
 */
fun reference() = File("../docs/reference.md").readText()

/**
 * A schema as the reference shows it: one SQL block, each part under its comment.
 */
fun sqlBlock(vararg parts: Pair<String, List<String>>) =
    "```sql\n" + parts.joinToString("\n\n") { (comment, statements) -> "-- $comment\n" + statements.joinToString("\n") { "$it;" } } + "\n```"
