/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package server.security

import org.http4k.ai.mcp.stateless.model.McpEntity
import org.http4k.ai.mcp.stateless.protocol.ServerMetaData
import org.http4k.ai.mcp.stateless.protocol.Version
import org.http4k.ai.mcp.stateless.server.security.OAuthMcpSecurity
import org.http4k.core.Uri
import org.http4k.filter.debug
import org.http4k.routing.stateless.mcp
import org.http4k.server.JettyLoom
import org.http4k.server.asServer

/**
 * This example demonstrates how to secure an MCP server with OAuth security built into the server.
 *
 * The security is exposed as a OAuth Protected Resource Server which lists the auth servers. This is the simplest
 * version of the configuration - there are other constructors of OAuthMcpSecurity available for more complex cases.
 */
fun main() {
    val secureMcpServer = mcp(
        ServerMetaData(McpEntity.of("http4k mcp server"), Version.of("0.1.0")),
        OAuthMcpSecurity(Uri.of("http://oauth-server"), Uri.of("http://mcp-server")) { it == "123" }
    )

    secureMcpServer
        .debug(debugStream = true)
        .asServer(JettyLoom(3001))
        .start()
}
