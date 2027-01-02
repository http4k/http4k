/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.model

import dev.forkhandles.values.StringValue
import dev.forkhandles.values.StringValueFactory
import dev.forkhandles.values.regex
import org.http4k.ai.mcp.stateless.util.McpJson
import org.http4k.ai.mcp.stateless.util.McpNodeType
import org.http4k.format.MoshiYaml
import se.ansman.kotshi.JsonSerializable
import java.security.MessageDigest

/**
 * A skill as a skills listing describes it: its `SKILL.md` URI, its frontmatter verbatim, and its files.
 */
@JsonSerializable
data class SkillEntry(
    val uri: McpUri,
    val frontmatter: McpNodeType,
    val resources: SkillResources
)

/**
 * The files of a skill: listed with their digests, or `dynamic` when the server generates them.
 */
sealed interface SkillResources {
    data class Files(val files: List<SkillFile>) : SkillResources {
        constructor(vararg files: SkillFile) : this(files.toList())
    }

    data object Dynamic : SkillResources
}

/**
 * One file of a skill, with the digest and byte size a client checks it against on read.
 */
@JsonSerializable
data class SkillFile(val uri: McpUri, val digest: SkillDigest, val size: Size)

class SkillDigest private constructor(value: String) : StringValue(value) {
    companion object : StringValueFactory<SkillDigest>(::SkillDigest, "sha256:[0-9a-f]{64}".regex) {
        fun sha256(bytes: ByteArray) =
            of("sha256:" + MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) })
    }
}

/**
 * The YAML frontmatter at the head of a `SKILL.md`, as the JSON object a skills listing carries.
 */
fun skillFrontmatter(skillMd: String): McpNodeType =
    McpJson.asJsonObject(MoshiYaml.asA(skillMd.removePrefix("---\n").substringBefore("\n---"), Map::class))
