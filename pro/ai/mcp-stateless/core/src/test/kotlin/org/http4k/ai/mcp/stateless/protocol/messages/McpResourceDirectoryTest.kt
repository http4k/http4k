/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.protocol.messages

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.isA
import org.http4k.ai.mcp.stateless.model.CacheScope
import org.http4k.ai.mcp.stateless.model.McpUri
import org.http4k.ai.mcp.stateless.model.ResourceName
import org.http4k.ai.mcp.stateless.model.TtlMs
import org.http4k.ai.mcp.stateless.util.McpJson
import org.http4k.connect.model.MimeType
import org.http4k.testing.Approver
import org.http4k.testing.JsonApprovalTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(JsonApprovalTest::class)
class McpResourceDirectoryTest {

    @Test
    fun `a directory-read request`(approver: Approver) = approver.roundTrips(
        McpResource.DirectoryRead.Request(
            McpResource.DirectoryRead.Request.Params(McpUri.of("skill://acme/billing/refunds"), "page-2"), 3L
        )
    )

    @Test
    fun `a directory-read result listing the direct children`(approver: Approver) = approver.roundTrips(
        McpResource.DirectoryRead.Response(
            McpResource.DirectoryRead.Response.Result(
                listOf(
                    McpResource(
                        McpUri.of("skill://acme/billing/refunds/SKILL.md"),
                        ResourceName.of("SKILL.md"),
                        mimeType = MimeType.of("text/markdown")
                    ),
                    McpResource(
                        McpUri.of("skill://acme/billing/refunds/examples"),
                        ResourceName.of("examples"),
                        mimeType = MimeType.of("inode/directory")
                    )
                ),
                nextCursor = "page-3",
                ttlMs = TtlMs.of(60000),
                cacheScope = CacheScope.private
            ),
            3L
        )
    )

    @Test
    fun `a directory-read body parses as its typed request`() {
        assertThat(
            McpJson.asA<McpJsonRpcRequest>(
                """{"jsonrpc":"2.0","id":1,"method":"resources/directory/read","params":{"uri":"skill://git-workflow"}}"""
            ),
            isA<McpResource.DirectoryRead.Request>()
        )
    }
}
