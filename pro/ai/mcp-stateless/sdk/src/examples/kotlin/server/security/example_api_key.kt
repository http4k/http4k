/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package server.security

import org.http4k.ai.mcp.stateless.model.McpEntity
import org.http4k.ai.mcp.stateless.protocol.ServerMetaData
import org.http4k.ai.mcp.stateless.protocol.Version
import org.http4k.ai.mcp.stateless.server.security.ApiKeyMcpSecurity
import org.http4k.filter.debug
import org.http4k.lens.Header
import org.http4k.lens.uuid
import org.http4k.routing.stateless.mcp
import org.http4k.server.JettyLoom
import org.http4k.server.asServer
import java.util.UUID

/**
 * This example demonstrates how to secure an MCP server with API key auth built into the server.
 */
fun main() {
    val secureMcpServer = mcp(
        ServerMetaData(McpEntity.of("http4k mcp server"), Version.of("0.1.0")),
        ApiKeyMcpSecurity(Header.uuid().required("API_KEY")) { it == UUID(0, 0) }
    )

    secureMcpServer
        .debug(debugStream = true)
        .asServer(JettyLoom(3001))
        .start()
}
