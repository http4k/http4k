/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.server.jsonrpc

import org.http4k.ai.mcp.server.asHttp
import org.http4k.ai.mcp.server.protocol.McpProtocol
import org.http4k.ai.mcp.server.protocol.McpSessionState.Invalid
import org.http4k.ai.mcp.server.protocol.McpSessionState.Valid
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.NOT_FOUND
import org.http4k.core.Status.Companion.OK
import org.http4k.core.with
import org.http4k.lens.Header
import org.http4k.lens.MCP_SESSION_ID
import org.http4k.routing.bind

/**
 * Routes inbound POST requests to the MCP server to the MCP protocol for processing and immediate response
 * via JSON RPC result messages.
 */
fun JsonRpcMcpConnection(protocol: McpProtocol<Unit>) = "/jsonrpc" bind { req: Request ->
    when (val sessionState = protocol.retrieveSession(req)) {
        is Valid -> {
            protocol.receive(Unit, sessionState, req).asHttp(OK)
                .with(Header.MCP_SESSION_ID of sessionState.session.id)
        }

        Invalid -> Response(NOT_FOUND)
    }
}
