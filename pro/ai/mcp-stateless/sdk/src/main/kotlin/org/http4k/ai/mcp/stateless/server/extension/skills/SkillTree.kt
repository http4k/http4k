/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.server.extension.skills

import org.http4k.ai.mcp.stateless.ResourceRequest
import org.http4k.ai.mcp.stateless.model.McpUri
import org.http4k.ai.mcp.stateless.model.Size
import org.http4k.ai.mcp.stateless.model.SkillDigest
import org.http4k.ai.mcp.stateless.model.SkillEntry
import org.http4k.ai.mcp.stateless.model.SkillFile
import org.http4k.ai.mcp.stateless.model.SkillResources.Files
import org.http4k.ai.mcp.stateless.model.skillFrontmatter
import org.http4k.ai.mcp.stateless.util.McpJson
import org.http4k.ai.mcp.stateless.util.McpNodeType
import java.nio.file.Files.isRegularFile
import java.nio.file.Files.walk
import java.nio.file.Path
import kotlin.io.path.name
import kotlin.io.path.readBytes

internal class SkillTree(private val root: Path) : SkillSource {
    private val files: Map<McpUri, Path> = walk(root).use { paths ->
        paths.filter(::isRegularFile).toList().associateBy(::uriOf).toSortedMap(compareBy { it.value })
    }

    private val skills = files.filterValues { it.name == SKILL_MD }.map { (uri, path) -> entryFor(uri, path) }

    override fun skills() = skills

    override fun read(req: ResourceRequest) = files[req.uri]?.readBytes()

    private fun entryFor(uri: McpUri, skillMd: Path): SkillEntry {
        val frontmatter = skillFrontmatter(skillMd.readBytes().decodeToString())
        requireNamedAndDescribed(uri, McpJson.fields(frontmatter).toMap(), skillMd.parent.name)
        val skillFiles = files.filterValues { it.startsWith(skillMd.parent) }.map { (fileUri, path) -> fileOf(fileUri, path) }
        requireWithinLimits(uri, skillFiles)
        return SkillEntry(uri, frontmatter, Files(skillFiles))
    }

    private fun requireNamedAndDescribed(uri: McpUri, frontmatter: Map<String, McpNodeType>, folder: String) {
        val name = frontmatter["name"]?.let(McpJson::text)
        require(name == folder) { "$uri: name '$name' must match its folder '$folder'" }
        require(frontmatter["description"]?.let(McpJson::text) != null) { "$uri: frontmatter has no description" }
    }

    private fun requireWithinLimits(uri: McpUri, skillFiles: List<SkillFile>) {
        require(skillFiles.size <= MAX_FILES) { "$uri: ${skillFiles.size} files is more than $MAX_FILES" }
        val totalSize = skillFiles.sumOf { it.size.value.toLong() }
        require(totalSize <= MAX_TOTAL_BYTES) { "$uri: $totalSize bytes is more than $MAX_TOTAL_BYTES" }
    }

    private fun uriOf(path: Path) = McpUri.of("skill://" + root.relativize(path).joinToString("/"))

    private fun fileOf(uri: McpUri, path: Path) = path.readBytes().let {
        SkillFile(uri, SkillDigest.sha256(it), Size.of(it.size))
    }
}

private const val SKILL_MD = "SKILL.md"
private const val MAX_FILES = 512
private const val MAX_TOTAL_BYTES = 16L * 1024 * 1024
