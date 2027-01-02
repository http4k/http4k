/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.protocol.messages

import org.http4k.ai.mcp.stateless.model.Completion
import org.http4k.ai.mcp.stateless.protocol.ProtocolVersion.Companion.LATEST_VERSION
import org.http4k.testing.Approver
import org.http4k.testing.JsonApprovalTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(JsonApprovalTest::class)
class CompleteResultTypeTest {

    @Test
    fun `tools list says it is complete`(approver: Approver) =
        approver.roundTrips(McpTool.List.Response(McpTool.List.Response.Result(emptyList()), 1L))

    @Test
    fun `prompts list says it is complete`(approver: Approver) =
        approver.roundTrips(McpPrompt.List.Response(McpPrompt.List.Response.Result(emptyList()), 1L))

    @Test
    fun `resources list says it is complete`(approver: Approver) =
        approver.roundTrips(McpResource.List.Response(McpResource.List.Response.Result(emptyList()), 1L))

    @Test
    fun `resource templates list says it is complete`(approver: Approver) =
        approver.roundTrips(McpResource.ListTemplates.Response(McpResource.ListTemplates.Response.Result(emptyList()), 1L))

    @Test
    fun `completion says it is complete`(approver: Approver) =
        approver.roundTrips(McpCompletion.Response(McpCompletion.Response.Result(Completion(listOf("one"))), 1L))

    @Test
    fun `discovery says it is complete`(approver: Approver) =
        approver.roundTrips(McpDiscover.Response(McpDiscover.Response.Result(listOf(LATEST_VERSION)), 1L))
}
