/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.server.websocket

import org.http4k.ai.mcp.server.protocol.McpProtocol
import org.http4k.ai.mcp.server.security.McpSecurity
import org.http4k.core.PolyFilter
import org.http4k.core.then
import org.http4k.filter.CatchAllWs
import org.http4k.filter.CorsAndRebindProtection
import org.http4k.filter.CorsPolicy
import org.http4k.filter.PolyFilters
import org.http4k.filter.ServerFilters
import org.http4k.routing.poly
import org.http4k.websocket.Websocket
import org.http4k.websocket.WsFilter
import org.http4k.websocket.then

/**
 * Non-standard (but compliant) MCP server setup for WS-based MCP Servers.
 */
fun WebsocketMcp(
    mcpProtocol: McpProtocol<Websocket>,
    security: McpSecurity,
    corsPolicy: CorsPolicy? = null
) = (corsPolicy?.let { PolyFilters.CorsAndRebindProtection(it) } ?: PolyFilter { it })
    .then(
        poly(
            security.routes +
                ServerFilters.CatchAllWs().then(
                    WsFilter(security).then(WebsocketMcpConnection(mcpProtocol))
                )
        )
    )
