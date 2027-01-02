/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.protocol.messages

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.isA
import com.natpryce.hamkrest.throws
import org.http4k.ai.mcp.stateless.model.CacheScope
import org.http4k.ai.mcp.stateless.model.McpUri
import org.http4k.ai.mcp.stateless.model.Size
import org.http4k.ai.mcp.stateless.model.SkillDigest
import org.http4k.ai.mcp.stateless.model.SkillEntry
import org.http4k.ai.mcp.stateless.model.SkillFile
import org.http4k.ai.mcp.stateless.model.SkillResources
import org.http4k.ai.mcp.stateless.model.TtlMs
import org.http4k.ai.mcp.stateless.util.McpJson
import org.http4k.testing.Approver
import org.http4k.testing.JsonApprovalTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(JsonApprovalTest::class)
class McpSkillTest {

    private val digest = SkillDigest.of("sha256:9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08")

    @Test
    fun `a skills-list request`(approver: Approver) = approver.roundTrips(
        McpSkill.List.Request(McpSkill.List.Request.Params("page-2"), 1L)
    )

    @Test
    fun `a skills-get request`(approver: Approver) = approver.roundTrips(
        McpSkill.Get.Request(McpSkill.Get.Request.Params(McpUri.of("skill://acme/billing/refunds/SKILL.md")), 2L)
    )

    @Test
    fun `a skills-list result listing each skill with its files`(approver: Approver) = approver.roundTrips(
        McpSkill.List.Response(
            McpSkill.List.Response.Result(
                skills = listOf(
                    SkillEntry(
                        McpUri.of("skill://git-workflow/SKILL.md"),
                        McpJson.obj(
                            "name" to McpJson.string("git-workflow"),
                            "description" to McpJson.string("Follow the team's git conventions"),
                            "license" to McpJson.string("MIT")
                        ),
                        SkillResources.Files(
                            SkillFile(McpUri.of("skill://git-workflow/SKILL.md"), digest, Size.of(1204)),
                            SkillFile(McpUri.of("skill://git-workflow/examples/commit.md"), digest, Size.of(312))
                        )
                    )
                ),
                nextCursor = "page-2",
                ttlMs = TtlMs.of(60000),
                cacheScope = CacheScope.private
            ),
            1L
        )
    )

    @Test
    fun `a skills-list result with a skill whose files are dynamic`(approver: Approver) = approver.roundTrips(
        McpSkill.List.Response(
            McpSkill.List.Response.Result(
                listOf(
                    SkillEntry(
                        McpUri.of("skill://reports/SKILL.md"),
                        McpJson.obj(
                            "name" to McpJson.string("reports"),
                            "description" to McpJson.string("Build this week's report")
                        ),
                        SkillResources.Dynamic
                    )
                )
            ),
            1L
        )
    )

    @Test
    fun `a skills-get result carrying one skill`(approver: Approver) = approver.roundTrips(
        McpSkill.Get.Response(
            McpSkill.Get.Response.Result(
                SkillEntry(
                    McpUri.of("skill://acme/billing/refunds/SKILL.md"),
                    McpJson.obj(
                        "name" to McpJson.string("refunds"),
                        "description" to McpJson.string("Process a customer refund")
                    ),
                    SkillResources.Files(
                        SkillFile(McpUri.of("skill://acme/billing/refunds/SKILL.md"), digest, Size.of(845))
                    )
                ),
                ttlMs = TtlMs.of(300000),
                cacheScope = CacheScope.private
            ),
            2L
        )
    )

    @Test
    fun `each skills method parses as its typed request`() {
        assertThat(request("skills/list", "{}"), isA<McpSkill.List.Request>())
        assertThat(request("skills/get", """{"uri":"skill://git-workflow/SKILL.md"}"""), isA<McpSkill.Get.Request>())
    }

    @Test
    fun `a file whose digest is not lowercase sha256 hex does not parse`() {
        assertThat(
            { McpJson.asA<SkillFile>("""{"uri":"skill://a/SKILL.md","digest":"sha256:${"F".repeat(64)}","size":1}""") },
            throws<Exception>()
        )
    }

    private fun request(method: String, params: String) =
        McpJson.asA<McpJsonRpcRequest>("""{"jsonrpc":"2.0","id":1,"method":"$method","params":$params}""")
}
