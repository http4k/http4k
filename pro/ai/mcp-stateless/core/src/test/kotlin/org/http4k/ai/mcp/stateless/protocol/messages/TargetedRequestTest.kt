/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.protocol.messages

import org.http4k.ai.mcp.stateless.model.McpUri
import org.http4k.ai.mcp.stateless.model.PromptName
import org.http4k.ai.mcp.stateless.util.McpJson
import org.http4k.ai.model.ToolName
import org.http4k.testing.Approver
import org.http4k.testing.JsonApprovalTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(JsonApprovalTest::class)
class TargetedRequestTest {

    @Test
    fun `a tools-call request`(approver: Approver) = approver.roundTrips(
        McpTool.Call.Request(McpTool.Call.Request.Params(ToolName.of("my_tool"), mapOf("a" to McpJson.string("b"))), "1")
    )

    @Test
    fun `a prompts-get request`(approver: Approver) = approver.roundTrips(
        McpPrompt.Get.Request(McpPrompt.Get.Request.Params(PromptName.of("my_prompt"), mapOf("a" to "b")), "1")
    )

    @Test
    fun `a resources-read request`(approver: Approver) = approver.roundTrips(
        McpResource.Read.Request(McpResource.Read.Request.Params(McpUri.of("https://example.com/thing.txt")), "1")
    )
}
