/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.server.extension.skills

import org.http4k.ai.mcp.stateless.model.McpUri
import org.http4k.ai.mcp.stateless.model.Meta
import org.http4k.ai.mcp.stateless.model.skillFrontmatter
import org.http4k.ai.mcp.stateless.protocol.ClientCapabilities
import org.http4k.ai.mcp.stateless.protocol.ProtocolVersion.Companion.LATEST_VERSION
import org.http4k.ai.mcp.stateless.protocol.ServerMetaData
import org.http4k.ai.mcp.stateless.protocol.messages.McpDiscover
import org.http4k.ai.mcp.stateless.protocol.messages.McpJsonRpcRequest
import org.http4k.ai.mcp.stateless.protocol.messages.McpResource
import org.http4k.ai.mcp.stateless.protocol.messages.McpSkill
import org.http4k.ai.mcp.stateless.protocol.messages.mirroredName
import org.http4k.ai.mcp.stateless.server.capability.resources
import org.http4k.ai.mcp.stateless.server.protocol.McpProtocol
import org.http4k.ai.mcp.stateless.util.McpJson
import org.http4k.core.ContentType.Companion.APPLICATION_JSON
import org.http4k.core.Method.POST
import org.http4k.core.Request
import org.http4k.lens.stateless.MetaKey
import org.http4k.lens.stateless.clientCapabilities
import org.http4k.lens.stateless.protocolVersion
import org.http4k.testing.Approver
import org.http4k.testing.JsonApprovalTest
import org.http4k.testing.assertApproved
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText

@ExtendWith(JsonApprovalTest::class)
class McpSkillsTest {

    private val skills = McpSkills(SkillSource.Classpath("/skills-fixture"))

    private val server = McpProtocol(
        ServerMetaData("skills-server", "1.0.0"),
        resources = resources(skills.resources),
        extensions = listOf(skills)
    )

    @Test
    fun `discovery declares the extension with directory reads, and resources`(approver: Approver) {
        approver.assertApproved(
            server(post("server/discover", McpDiscover.Request(McpDiscover.Request.Params(meta), "1"))).bodyString(),
            APPLICATION_JSON
        )
    }

    @Test
    fun `lists every skill in one page`(approver: Approver) {
        approver.assertApproved(
            server(post("skills/list", McpSkill.List.Request(McpSkill.List.Request.Params(_meta = meta), "1"))).bodyString(),
            APPLICATION_JSON
        )
    }

    @Test
    fun `gets one skill by its SKILL md URI`(approver: Approver) {
        approver.assertApproved(server(get("skill://git-workflow/SKILL.md")).bodyString(), APPLICATION_JSON)
    }

    @Test
    fun `a URI that is not a served SKILL md is invalid params`(approver: Approver) {
        approver.assertApproved(server(get("skill://git-workflow/examples/commit.md")).bodyString(), APPLICATION_JSON)
    }

    @Test
    fun `reads a skill file through resources-read`(approver: Approver) {
        approver.assertApproved(
            server(
                post(
                    "resources/read", McpResource.Read.Request(
                        McpResource.Read.Request.Params(McpUri.of("skill://git-workflow/SKILL.md"), _meta = meta), "1"
                    )
                )
            ).bodyString(),
            APPLICATION_JSON
        )
    }

    @Test
    fun `lists each skill file as a resource, naming a SKILL md from its frontmatter`(approver: Approver) {
        approver.assertApproved(
            server(post("resources/list", McpResource.List.Request(McpResource.List.Request.Params(_meta = meta), "1")))
                .bodyString(),
            APPLICATION_JSON
        )
    }

    @Test
    fun `reads the direct children of a skill directory`(approver: Approver) {
        approver.assertApproved(server(directory("skill://acme/billing/refunds")).bodyString(), APPLICATION_JSON)
    }

    @Test
    fun `reads a directory above any skill`(approver: Approver) {
        approver.assertApproved(server(directory("skill://acme")).bodyString(), APPLICATION_JSON)
    }

    @Test
    fun `a URI that is not a directory is invalid params`(approver: Approver) {
        approver.assertApproved(server(directory("skill://git-workflow/SKILL.md")).bodyString(), APPLICATION_JSON)
    }

    private fun directory(uri: String) = post(
        "resources/directory/read",
        McpResource.DirectoryRead.Request(McpResource.DirectoryRead.Request.Params(McpUri.of(uri), _meta = meta), "1")
    )

    @Test
    fun `reads a JSON skill file as text`(@TempDir root: Path, approver: Approver) {
        root.resolve("config").createDirectories().apply {
            resolve("SKILL.md").writeText("---\nname: config\ndescription: Read the config\n---\n")
            resolve("settings.json").writeText("""{"retries":3}""")
        }
        val skills = McpSkills(SkillSource.Directory(root))
        val server = McpProtocol(ServerMetaData("skills-server", "1.0.0"), *skills.resources.toTypedArray(), extensions = listOf(skills))

        approver.assertApproved(server(read("skill://config/settings.json")).bodyString(), APPLICATION_JSON)
    }

    @Test
    fun `lists the skills of every source, in order`(@TempDir root: Path, approver: Approver) {
        approver.assertApproved(twoSources(root)(list()).bodyString(), APPLICATION_JSON)
    }

    @Test
    fun `reads a file from any of its sources`(@TempDir root: Path, approver: Approver) {
        approver.assertApproved(twoSources(root)(read("skill://config/SKILL.md")).bodyString(), APPLICATION_JSON)
    }

    private fun twoSources(root: Path): McpProtocol {
        root.resolve("config").createDirectories().resolve("SKILL.md")
            .writeText("---\nname: config\ndescription: Read the config\n---\n")
        val skills = McpSkills(SkillSource.Classpath("/skills-fixture"), SkillSource.Directory(root))
        return McpProtocol(ServerMetaData("skills-server", "1.0.0"), *skills.resources.toTypedArray(), extensions = listOf(skills))
    }

    @Test
    fun `lists a dynamic skill with dynamic resources`(approver: Approver) {
        approver.assertApproved(dynamicServer(list()).bodyString(), APPLICATION_JSON)
    }

    @Test
    fun `a dynamic skill makes each file when it is read, from the request`(approver: Approver) {
        approver.assertApproved(
            dynamicServer(read("skill://tenant-guide/SKILL.md").header("x-tenant", "acme")).bodyString(),
            APPLICATION_JSON
        )
    }

    @Test
    fun `a file a dynamic skill does not make is not found`(approver: Approver) {
        approver.assertApproved(dynamicServer(read("skill://tenant-guide/missing.md")).bodyString(), APPLICATION_JSON)
    }

    @Test
    fun `a dynamic skill directory holds only its SKILL md`(approver: Approver) {
        approver.assertApproved(dynamicServer(directory("skill://tenant-guide")).bodyString(), APPLICATION_JSON)
    }

    private val tenantGuide = "---\nname: tenant-guide\ndescription: How this tenant works\n---\n"

    private val dynamicServer by lazy {
        val skills = McpSkills(
            SkillSource.Dynamic(McpUri.of("skill://tenant-guide/SKILL.md"), skillFrontmatter(tenantGuide)) { req ->
                when (req.uri.value) {
                    "skill://tenant-guide/SKILL.md" -> "$tenantGuide\nThe ${req.connectRequest?.header("x-tenant")} tenant.\n".toByteArray()
                    "skill://tenant-guide/reference/limits.md" -> "Ten requests a second.\n".toByteArray()
                    else -> null
                }
            }
        )
        McpProtocol(ServerMetaData("skills-server", "1.0.0"), *skills.resources.toTypedArray(), extensions = listOf(skills))
    }

    private fun list() = post("skills/list", McpSkill.List.Request(McpSkill.List.Request.Params(_meta = meta), "1"))

    private fun read(uri: String) =
        post("resources/read", McpResource.Read.Request(McpResource.Read.Request.Params(McpUri.of(uri), _meta = meta), "1"))

    private fun get(uri: String) =
        post("skills/get", McpSkill.Get.Request(McpSkill.Get.Request.Params(McpUri.of(uri), _meta = meta), "1"))

    private val meta = MetaKey.clientCapabilities().toLens()(
        ClientCapabilities(), MetaKey.protocolVersion().toLens()(LATEST_VERSION, Meta.default)
    )

    private fun post(method: String, message: McpJsonRpcRequest) = Request(POST, "/mcp")
        .header("mcp-protocol-version", LATEST_VERSION.value)
        .header("mcp-method", method)
        .header("mcp-name", message.mirroredName())
        .body(McpJson.asFormatString(message))
}
