/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.protocol.messages

import org.http4k.ai.mcp.stateless.model.ResultType
import org.http4k.ai.mcp.stateless.util.McpJson
import org.http4k.testing.Approver
import org.http4k.testing.JsonApprovalTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(JsonApprovalTest::class)
class InputRequestWireTest {

    @Test
    fun `an input request keeps its wire shape`(approver: Approver) = approver.roundTrips(
        McpTool.Call.Response.Result(
            resultType = ResultType.input_required,
            inputRequests = mapOf(
                "q" to McpElicitation.Create(McpElicitation.Create.Params.Form("your name?", McpJson.obj()))
            ),
            requestState = "state-1"
        )
    )
}
