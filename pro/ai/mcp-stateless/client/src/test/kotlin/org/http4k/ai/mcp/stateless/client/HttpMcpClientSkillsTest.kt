/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.client

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import dev.forkhandles.result4k.Failure
import dev.forkhandles.result4k.Success
import dev.forkhandles.result4k.map
import dev.forkhandles.result4k.valueOrNull
import org.http4k.ai.mcp.stateless.McpError
import org.http4k.ai.mcp.stateless.McpError.Protocol
import org.http4k.ai.mcp.stateless.ResourceRequest
import org.http4k.ai.mcp.stateless.SkillMismatch
import org.http4k.ai.mcp.stateless.client.http.HttpMcpClient
import org.http4k.ai.mcp.stateless.model.McpUri
import org.http4k.ai.mcp.stateless.model.Resource
import org.http4k.ai.mcp.stateless.model.Size
import org.http4k.ai.mcp.stateless.model.SkillDigest
import org.http4k.ai.mcp.stateless.model.SkillEntry
import org.http4k.ai.mcp.stateless.model.SkillFile
import org.http4k.ai.mcp.stateless.model.SkillResources.Files
import org.http4k.ai.mcp.stateless.model.skillFrontmatter
import org.http4k.ai.mcp.stateless.protocol.ServerMetaData
import org.http4k.ai.mcp.stateless.protocol.messages.McpJsonRpcRequest
import org.http4k.ai.mcp.stateless.protocol.messages.McpResource
import org.http4k.ai.mcp.stateless.server.extension.skills.McpSkills
import org.http4k.ai.mcp.stateless.server.extension.skills.SkillSource
import org.http4k.ai.mcp.stateless.server.security.NoMcpSecurity
import org.http4k.ai.mcp.stateless.util.McpJson
import org.http4k.ai.mcp.stateless.util.McpNodeType
import org.http4k.connect.model.MimeType
import org.http4k.core.ContentType.Companion.APPLICATION_JSON
import org.http4k.core.HttpHandler
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.OK
import org.http4k.core.Uri
import org.http4k.jsonrpc.ErrorMessage.Companion.MethodNotFound
import org.http4k.lens.contentType
import org.http4k.routing.stateless.mcp
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText

class HttpMcpClientSkillsTest {

    @TempDir
    lateinit var root: Path

    private val source by lazy {
        root.resolve("git-workflow").createDirectories().apply {
            resolve("SKILL.md").writeText("---\nname: git-workflow\ndescription: Follow the team git conventions\n---\n\nUse conventional commits.\n")
            resolve("examples").createDirectories().resolve("commit.md").writeText("feat(api): add refunds\n")
        }
        SkillSource.Directory(root)
    }

    private val gitWorkflow = McpUri.of("skill://git-workflow/SKILL.md")
    private val example = McpUri.of("skill://git-workflow/examples/commit.md")

    private fun client(skillSource: SkillSource = source, http: (HttpHandler) -> HttpHandler = { it }): McpClient {
        val skills = McpSkills(skillSource)
        val server = mcp(ServerMetaData("skills", "1.0.0"), NoMcpSecurity, *skills.resources.toTypedArray(), extensions = listOf(skills))
        return HttpMcpClient(Uri.of("/mcp"), http = http(server.http!!))
    }

    private fun readsNothing(next: HttpHandler): HttpHandler = { req ->
        when (req.header("mcp-method")) {
            "resources/read" -> Response(OK).contentType(APPLICATION_JSON).body(
                McpJson.asFormatString(
                    McpResource.Read.Response(
                        McpResource.Read.Response.Result(emptyList()),
                        McpJson.asA<McpJsonRpcRequest>(req.bodyString()).id
                    )
                )
            )

            else -> next(req)
        }
    }

    @Test
    fun `lists every skill the server serves`() {
        client().use { assertThat(it.skills().list(), equalTo(Success(source.skills()))) }
    }

    @Test
    fun `gets one skill by its SKILL md URI`() {
        client().use {
            assertThat(it.skills().get(gitWorkflow), equalTo(Success(source.skills().single())))
        }
    }

    @Test
    fun `reads a file of a skill it holds, once it matches the entry`() {
        client().use {
            val skill = it.skills().get(gitWorkflow).valueOrNull()!!

            assertThat(
                it.skills().read(skill, example),
                equalTo(Success(Resource.Content.Text("feat(api): add refunds\n", example, MimeType.of("text/markdown"))))
            )
        }
    }

    @Test
    fun `refuses to read a file the entry it holds does not list`() {
        client().use {
            val skill = it.skills().get(gitWorkflow).valueOrNull()!!
            val onlySkillMd = skill.copy(resources = Files((skill.resources as Files).files.filter { f -> f.uri == gitWorkflow }))

            assertThat(
                it.skills().read(onlySkillMd, example),
                equalTo(Failure(McpError.Skill(SkillMismatch.NotListed(example))))
            )
        }
    }

    @Test
    fun `a listed file the server sends no contents for is a mismatch`() {
        client(http = ::readsNothing).use {
            assertThat(
                it.skills().read(it.skills().get(gitWorkflow).valueOrNull()!!, example),
                equalTo(Failure(McpError.Skill(SkillMismatch.NoContents(example))))
            )
        }
    }

    @Test
    fun `a file whose length is not the listed size is a size mismatch`() {
        val body = "feat(api): add refunds\n".toByteArray()
        val listed = SkillFile(example, SkillDigest.sha256(body), Size.of(999))

        client(lying(listed, body)).use {
            assertThat(
                it.skills().read(it.skills().get(gitWorkflow).valueOrNull()!!, example),
                equalTo(Failure(McpError.Skill(SkillMismatch.Size(example, 999, body.size))))
            )
        }
    }

    @Test
    fun `a file of the listed size whose hash differs is a digest mismatch`() {
        val body = "feat(api): add refunds\n".toByteArray()
        val other = SkillDigest.sha256("something else".toByteArray())
        val listed = SkillFile(example, other, Size.of(body.size))

        client(lying(listed, body)).use {
            assertThat(
                it.skills().read(it.skills().get(gitWorkflow).valueOrNull()!!, example),
                equalTo(Failure(McpError.Skill(SkillMismatch.Digest(example, other, SkillDigest.sha256(body)))))
            )
        }
    }

    @Test
    fun `a SKILL md whose frontmatter differs from the entry is a frontmatter mismatch`() {
        val body = "unused".toByteArray()
        val claimed = skillFrontmatter("---\nname: git-workflow\ndescription: Something else\n---\n")

        client(lying(SkillFile(example, SkillDigest.sha256(body), Size.of(body.size)), body, claimed)).use {
            assertThat(
                it.skills().read(it.skills().get(gitWorkflow).valueOrNull()!!, gitWorkflow),
                equalTo(Failure(McpError.Skill(SkillMismatch.Frontmatter(gitWorkflow, "description"))))
            )
        }
    }

    @Test
    fun `reads the direct children of a skill directory when the server declares directory reads`() {
        client().use {
            assertThat(
                it.skills().directory(McpUri.of("skill://git-workflow")).map { children -> children.map(McpResource::uri) },
                equalTo(Success(listOf(McpUri.of("skill://git-workflow/SKILL.md"), McpUri.of("skill://git-workflow/examples"))))
            )
        }
    }

    @Test
    fun `does not ask a server that does not declare directory reads`() {
        val sent = mutableListOf<String>()
        val server = mcp(ServerMetaData("plain", "1.0.0"), NoMcpSecurity)
        val recording = { req: Request -> server.http!!(req.also { sent += it.header("mcp-method").orEmpty() }) }

        HttpMcpClient(Uri.of("/mcp"), http = recording).use {
            assertThat(it.skills().directory(McpUri.of("skill://git-workflow")), equalTo(Failure(Protocol(MethodNotFound))))
        }
        assertThat(sent, equalTo(listOf("server/discover")))
    }

    private val skillMd = "---\nname: git-workflow\ndescription: Follow the team git conventions\n---\n".toByteArray()

    private fun lying(
        listed: SkillFile,
        body: ByteArray,
        frontmatter: McpNodeType = skillFrontmatter(skillMd.decodeToString())
    ) = object : SkillSource {
        private val entry = SkillEntry(
            gitWorkflow,
            frontmatter,
            Files(SkillFile(gitWorkflow, SkillDigest.sha256(skillMd), Size.of(skillMd.size)), listed)
        )

        override fun skills() = listOf(entry)
        override fun read(req: ResourceRequest) = if (req.uri == gitWorkflow) skillMd else body
    }
}
