/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.protocol.messages

import org.http4k.ai.mcp.stateless.protocol.ProtocolVersion
import org.http4k.ai.mcp.stateless.util.McpJson
import org.http4k.core.ContentType.Companion.APPLICATION_JSON
import org.http4k.jsonrpc.ErrorMessage
import org.http4k.testing.Approver
import org.http4k.testing.JsonApprovalTest
import org.http4k.testing.assertApproved
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(JsonApprovalTest::class)
class McpErrorsTest {

    @Test
    fun `header mismatch uses -32020`(approver: Approver) =
        approver.approves(HeaderMismatchError("Mcp-Name mismatch"))

    @Test
    fun `missing required client capability uses -32021 with a capabilities object in data`(approver: Approver) =
        approver.approves(MissingRequiredClientCapabilityError(listOf("sampling")))

    @Test
    fun `a missing required extension is nested under extensions in data`(approver: Approver) =
        approver.approves(MissingRequiredClientCapabilityError(requiredExtensions = listOf("io.modelcontextprotocol/tasks")))

    @Test
    fun `unsupported protocol version uses -32022 with requested + supported in data`(approver: Approver) =
        approver.approves(
            UnsupportedProtocolVersionError(ProtocolVersion.of("1900-01-01"), listOf(ProtocolVersion.of("2026-07-28")))
        )
}

private fun Approver.approves(error: ErrorMessage) =
    assertApproved(McpJson.asFormatString(error(McpJson)), APPLICATION_JSON)
