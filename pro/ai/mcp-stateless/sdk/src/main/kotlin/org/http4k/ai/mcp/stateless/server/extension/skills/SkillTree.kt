/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 */
package org.http4k.ai.mcp.stateless.server.extension.skills

import org.http4k.ai.mcp.stateless.model.McpUri
import org.http4k.ai.mcp.stateless.model.Size
import org.http4k.ai.mcp.stateless.model.SkillDigest
import org.http4k.ai.mcp.stateless.model.SkillEntry
import org.http4k.ai.mcp.stateless.model.SkillFile
import org.http4k.ai.mcp.stateless.model.SkillResources.Files
import org.http4k.ai.mcp.stateless.util.McpJson
import org.http4k.format.MoshiYaml
import java.nio.file.Files.isRegularFile
import java.nio.file.Files.walk
import java.nio.file.Path
import java.security.MessageDigest
import kotlin.io.path.name
import kotlin.io.path.readBytes

internal class SkillTree(private val root: Path) : SkillSource {
    private val files: Map<McpUri, Path> = walk(root).use { paths ->
        paths.filter(::isRegularFile).toList().associateBy(::uriOf).toSortedMap(compareBy { it.value })
    }

    private val skills = files.filterValues { it.name == SKILL_MD }.map { (uri, path) -> entryFor(uri, path) }

    override fun skills() = skills

    override fun read(uri: McpUri) = files[uri]?.readBytes()

    private fun entryFor(uri: McpUri, skillMd: Path): SkillEntry {
        val frontmatter = frontmatterOf(skillMd.readBytes().decodeToString())
        requireNamedAndDescribed(uri, frontmatter, skillMd.parent.name)
        val skillFiles = files.filterValues { it.startsWith(skillMd.parent) }.map { (fileUri, path) -> fileOf(fileUri, path) }
        requireWithinLimits(uri, skillFiles)
        return SkillEntry(uri, McpJson.asJsonObject(frontmatter), Files(skillFiles))
    }

    private fun requireNamedAndDescribed(uri: McpUri, frontmatter: Map<*, *>, folder: String) {
        val name = frontmatter["name"]
        require(name == folder) { "$uri: name '$name' must match its folder '$folder'" }
        require(frontmatter["description"] is String) { "$uri: frontmatter has no description" }
    }

    private fun requireWithinLimits(uri: McpUri, skillFiles: List<SkillFile>) {
        require(skillFiles.size <= MAX_FILES) { "$uri: ${skillFiles.size} files is more than $MAX_FILES" }
        val totalSize = skillFiles.sumOf { it.size.value.toLong() }
        require(totalSize <= MAX_TOTAL_BYTES) { "$uri: $totalSize bytes is more than $MAX_TOTAL_BYTES" }
    }

    private fun uriOf(path: Path) = McpUri.of("skill://" + root.relativize(path).joinToString("/"))

    private fun fileOf(uri: McpUri, path: Path) = path.readBytes().let {
        SkillFile(uri, SkillDigest.of("sha256:" + sha256(it)), Size.of(it.size))
    }

    private fun frontmatterOf(text: String): Map<*, *> =
        MoshiYaml.asA(text.removePrefix("---\n").substringBefore("\n---"), Map::class)

    private fun sha256(bytes: ByteArray) =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}

private const val SKILL_MD = "SKILL.md"
private const val MAX_FILES = 512
private const val MAX_TOTAL_BYTES = 16L * 1024 * 1024
