/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.server.extension.skills

import org.http4k.ai.mcp.stateless.ResourceRequest
import org.http4k.ai.mcp.stateless.ResourceResponse
import org.http4k.ai.mcp.stateless.model.CacheScope
import org.http4k.ai.mcp.stateless.model.McpUri
import org.http4k.ai.mcp.stateless.model.Resource
import org.http4k.ai.mcp.stateless.model.ResourceName
import org.http4k.ai.mcp.stateless.model.SkillEntry
import org.http4k.ai.mcp.stateless.model.SkillFile
import org.http4k.ai.mcp.stateless.model.SkillResources
import org.http4k.ai.mcp.stateless.model.SkillResources.Files
import org.http4k.ai.mcp.stateless.protocol.McpException
import org.http4k.ai.mcp.stateless.protocol.McpRpcMethod.Companion.of
import org.http4k.ai.mcp.stateless.protocol.messages.McpJsonRpcErrorResponse
import org.http4k.ai.mcp.stateless.protocol.messages.McpResource
import org.http4k.ai.mcp.stateless.protocol.messages.McpSkill
import org.http4k.ai.mcp.stateless.protocol.messages.ResourceNotFoundError
import org.http4k.ai.mcp.stateless.protocol.messages.SKILLS_EXTENSION
import org.http4k.ai.mcp.stateless.server.capability.DirectoryResources.Companion.DEFAULT_TEXT_TYPES
import org.http4k.ai.mcp.stateless.server.capability.ResourceCapability
import org.http4k.ai.mcp.stateless.server.protocol.McpRequest
import org.http4k.ai.mcp.stateless.server.protocol.McpResponse
import org.http4k.ai.mcp.stateless.server.protocol.McpResponse.Accepted
import org.http4k.ai.mcp.stateless.server.protocol.McpResponse.Ok
import org.http4k.ai.mcp.stateless.server.protocol.McpServerExtension
import org.http4k.ai.mcp.stateless.util.McpJson
import org.http4k.connect.model.Base64Blob
import org.http4k.connect.model.MimeType
import org.http4k.core.ContentType
import org.http4k.core.MimeTypes
import org.http4k.jsonrpc.ErrorMessage.Companion.InvalidParams
import org.http4k.routing.stateless.bind

private val TEXT_MARKDOWN = ContentType("text/markdown")
private val INODE_DIRECTORY = ContentType("inode/directory")
private val mimeTypes = MimeTypes()

/**
 * The `io.modelcontextprotocol/skills` extension (SEP-2640), serving the skills of each [SkillSource] in order.
 * Register it in `extensions`, and bind [resources] so its files can be read.
 */
class McpSkills(private vararg val sources: SkillSource) : McpServerExtension {
    override val name = SKILLS_EXTENSION
    override val config = mapOf("directoryRead" to true)
    override val methods = setOf(of("skills/list"), of("skills/get"), of("resources/directory/read"))

    /**
     * The skill files, served through `resources/read`.
     */
    val resources: List<ResourceCapability> get() = files

    private val files by lazy { skillFiles().map(::bound) + dynamicSkills().map(::boundDynamic) }

    private fun dynamicSkills() = skills().filter { it.resources == SkillResources.Dynamic }

    override fun invoke(mcp: McpRequest): McpResponse = when (val message = mcp.message) {
        is McpSkill.List.Request -> Ok(McpSkill.List.Response(McpSkill.List.Response.Result(skills()), message.id))

        is McpSkill.Get.Request -> skills().firstOrNull { it.uri == message.params.uri }
            ?.let { Ok(McpSkill.Get.Response(McpSkill.Get.Response.Result(it), message.id)) }
            ?: invalidParams(message.id)

        is McpResource.DirectoryRead.Request -> childrenOf(message.params.uri)
            .takeIf { it.isNotEmpty() }
            ?.let { Ok(McpResource.DirectoryRead.Response(McpResource.DirectoryRead.Response.Result(it), message.id)) }
            ?: invalidParams(message.id)

        else -> Accepted
    }

    private fun skills() = sources.flatMap { it.skills() }

    private fun skillFiles(): List<Pair<SkillFile, Resource>> {
        val skills = skills().associateBy { it.uri }
        return skills()
            .flatMap { (it.resources as? Files)?.files.orEmpty() }
            .distinctBy { it.uri }
            .map { file -> file to (skills[file.uri]?.let { skillMd(file, it) } ?: plain(file)) }
    }

    private fun skillMd(file: SkillFile, skill: SkillEntry) = Resource.Static(
        file.uri,
        ResourceName.of(skill.field("name")),
        skill.field("description"),
        MimeType.of(TEXT_MARKDOWN),
        file.size
    )

    private fun plain(file: SkillFile) = Resource.Static(
        file.uri,
        ResourceName.of(file.uri.value.substringAfterLast('/')),
        mimeType = MimeType.of(mimeTypes.forFile(file.uri.value)),
        size = file.size
    )

    private fun childrenOf(directory: McpUri): List<McpResource> {
        dynamicSkills().firstOrNull { it.uri.value == directory.value + "/SKILL.md" }?.let {
            return listOf(McpResource(it.uri, ResourceName.of(it.field("name")), it.field("description"), mimeType = MimeType.of(TEXT_MARKDOWN)))
        }
        val prefix = directory.value + "/"
        val below = files.map { it.toResource() }.filter { it.uri != null }
            .mapNotNull { resource -> resource.uri?.value?.takeIf { it.startsWith(prefix) }?.let { it.removePrefix(prefix) to resource } }
        val (inFolders, direct) = below.partition { (rest) -> rest.contains('/') }
        val folders = inFolders.map { (rest) -> rest.substringBefore('/') }.distinct()
            .map { McpResource(McpUri.of(prefix + it), ResourceName.of(it), mimeType = MimeType.of(INODE_DIRECTORY)) }
        return (direct.map { it.second } + folders).sortedBy { it.uri?.value }
    }

    private fun bound(fileAndResource: Pair<SkillFile, Resource>): ResourceCapability {
        val (file, resource) = fileAndResource
        return resource bind { req ->
            val bytes = requireNotNull(read(req)) { "${file.uri} is listed but cannot be read" }
            ResourceResponse.Ok(listOf(contentOf(file.uri, resource.mimeType, bytes)))
        }
    }

    // one template over the skill's folder, so every file it makes is read through the source; private, since the
    // content may differ by caller
    private fun boundDynamic(skill: SkillEntry): ResourceCapability {
        val folder = skill.uri.value.removeSuffix("/SKILL.md")
        return Resource.Templated(
            "$folder/{+path}", skill.field("name"), skill.field("description"), cacheScope = CacheScope.private
        ) bind { req ->
            val bytes = read(req) ?: throw McpException(ResourceNotFoundError(req.uri))
            ResourceResponse.Ok(listOf(contentOf(req.uri, MimeType.of(mimeTypes.forFile(req.uri.value)), bytes)))
        }
    }

    private fun read(req: ResourceRequest) = sources.firstNotNullOfOrNull { it.read(req) }

    private fun contentOf(uri: McpUri, mimeType: MimeType?, bytes: ByteArray): Resource.Content {
        return when (mimeType != null && DEFAULT_TEXT_TYPES(ContentType(mimeType.value))) {
            true -> Resource.Content.Text(bytes.decodeToString(), uri, mimeType)
            false -> Resource.Content.Blob(Base64Blob.encode(bytes), uri, mimeType)
        }
    }

    private fun SkillEntry.field(name: String) = McpJson.text(McpJson.fields(frontmatter).toMap().getValue(name))

    private fun invalidParams(id: Any?) = Ok(McpJsonRpcErrorResponse(id, InvalidParams))
}
