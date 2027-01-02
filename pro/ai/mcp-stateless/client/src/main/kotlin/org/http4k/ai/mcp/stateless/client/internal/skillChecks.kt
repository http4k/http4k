/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.client.internal

import dev.forkhandles.result4k.Failure
import dev.forkhandles.result4k.Success
import org.http4k.ai.mcp.stateless.McpError
import org.http4k.ai.mcp.stateless.McpResult
import org.http4k.ai.mcp.stateless.SkillMismatch
import org.http4k.ai.mcp.stateless.model.McpUri
import org.http4k.ai.mcp.stateless.model.Resource
import org.http4k.ai.mcp.stateless.model.SkillDigest
import org.http4k.ai.mcp.stateless.model.SkillEntry
import org.http4k.ai.mcp.stateless.model.SkillFile
import org.http4k.ai.mcp.stateless.model.SkillResources.Dynamic
import org.http4k.ai.mcp.stateless.model.SkillResources.Files
import org.http4k.ai.mcp.stateless.model.skillFrontmatter
import org.http4k.ai.mcp.stateless.protocol.ServerCapabilities
import org.http4k.ai.mcp.stateless.protocol.messages.SKILLS_EXTENSION
import org.http4k.ai.mcp.stateless.util.McpJson
import org.http4k.ai.mcp.stateless.util.McpNodeType
import java.util.Base64

/**
 * The listed file a read of [uri] is checked against: none for a dynamic skill, which lists no files.
 */
internal fun SkillEntry.listedFile(uri: McpUri): McpResult<SkillFile?> = when (val resources = resources) {
    is Dynamic -> Success(null)

    is Files -> resources.files.firstOrNull { it.uri == uri }
        ?.let(::Success) ?: Failure(McpError.Skill(SkillMismatch.NotListed(uri)))
}

internal fun Resource.Content.checkedAgainst(file: SkillFile?, skill: SkillEntry): McpResult<Resource.Content> {
    if (file == null) return Success(this)
    val bytes = bytes()
    val digest = SkillDigest.sha256(bytes)
    val differingField = if (uri == skill.uri) firstDifferingField(skill.frontmatter, bytes.decodeToString()) else null
    return when {
        bytes.size != file.size.value -> Failure(McpError.Skill(SkillMismatch.Size(uri, file.size.value, bytes.size)))
        digest != file.digest -> Failure(McpError.Skill(SkillMismatch.Digest(uri, file.digest, digest)))
        differingField != null -> Failure(McpError.Skill(SkillMismatch.Frontmatter(uri, differingField)))
        else -> Success(this)
    }
}

private fun firstDifferingField(listed: McpNodeType, skillMd: String): String? {
    val expected = McpJson.fields(listed).toMap()
    val received = McpJson.fields(skillFrontmatter(skillMd)).toMap()
    return (expected.keys + received.keys).firstOrNull { expected[it] != received[it] }
}

private fun Resource.Content.bytes() = when (this) {
    is Resource.Content.Text -> text.encodeToByteArray()
    is Resource.Content.Blob -> Base64.getDecoder().decode(blob.value)
    is Resource.Content.Unknown -> ByteArray(0)
}

internal fun ServerCapabilities.readsSkillDirectories() =
    (extensions[SKILLS_EXTENSION] as? Map<*, *>)?.get("directoryRead") == true
