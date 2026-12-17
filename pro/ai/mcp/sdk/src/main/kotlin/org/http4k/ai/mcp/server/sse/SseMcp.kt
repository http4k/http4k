/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
@file:JvmName("StandardSseMcpKt")

package org.http4k.ai.mcp.server.sse

import org.http4k.ai.mcp.server.protocol.McpProtocol
import org.http4k.ai.mcp.server.security.McpSecurity
import org.http4k.core.HttpFilter
import org.http4k.core.PolyFilter
import org.http4k.core.then
import org.http4k.filter.CatchAllSse
import org.http4k.filter.CorsAndRebindProtection
import org.http4k.filter.CorsPolicy
import org.http4k.filter.PolyFilters
import org.http4k.filter.ServerFilters
import org.http4k.filter.ServerFilters.CatchAll
import org.http4k.filter.ServerFilters.CatchLensFailure
import org.http4k.routing.poly
import org.http4k.routing.routes
import org.http4k.sse.Sse
import org.http4k.sse.SseFilter
import org.http4k.sse.then

/**
 * Standard MCP server setup for SSE-based MCP Servers.
 */
fun SseMcp(
    mcpProtocol: McpProtocol<Sse>,
    security: McpSecurity,
    corsPolicy: CorsPolicy? = null
) = (corsPolicy?.let { PolyFilters.CorsAndRebindProtection(it) } ?: PolyFilter { it })
    .then(
        poly(
            ServerFilters.CatchAllSse().then(SseFilter(security).then(SseOutboundMcpConnection(mcpProtocol))),
            CatchAll().then(CatchLensFailure())
                .then(routes(security.routes + HttpFilter(security).then(SseInboundMcpConnection(mcpProtocol)))),
        )
    )
