/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.client

import org.http4k.ai.mcp.stateless.client.http.HttpMcpClient
import org.http4k.ai.mcp.stateless.model.McpEntity
import org.http4k.ai.mcp.stateless.model.auth.OAuthClientCredentials
import org.http4k.ai.mcp.stateless.protocol.ClientCapabilities
import org.http4k.ai.mcp.stateless.protocol.Version
import org.http4k.ai.mcp.stateless.protocol.withExtensions
import org.http4k.core.ContentType.Companion.APPLICATION_JSON
import org.http4k.core.Response
import org.http4k.core.Status.Companion.OK
import org.http4k.core.Uri
import org.http4k.testing.Approver
import org.http4k.testing.JsonApprovalTest
import org.http4k.testing.assertApproved
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import java.util.concurrent.atomic.AtomicReference

@ExtendWith(JsonApprovalTest::class)
class ClientMetaTest {

    @Test
    fun `each request self-describes via reserved _meta`(approver: Approver) {
        val captured = AtomicReference<String>()
        val client = HttpMcpClient(
            Uri.of("/mcp"),
            entity = McpEntity.of("my-client"),
            version = Version.of("9.9.9"),
            http = { req -> captured.set(req.bodyString()); Response(OK).body("""{"jsonrpc":"2.0","id":"1","result":{"tools":[]}}""") }
        )

        client.tools().list()

        approver.assertApproved(captured.get(), APPLICATION_JSON)
    }

    @Test
    fun `a client declares the client credentials extension`(approver: Approver) {
        val captured = AtomicReference<String>()
        val client = HttpMcpClient(
            Uri.of("/mcp"),
            http = { req -> captured.set(req.bodyString()); Response(OK).body("""{"jsonrpc":"2.0","id":"1","result":{"tools":[]}}""") },
            capabilities = ClientCapabilities().withExtensions(OAuthClientCredentials)
        )

        client.tools().list()

        approver.assertApproved(captured.get(), APPLICATION_JSON)
    }
}
