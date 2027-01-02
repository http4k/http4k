/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.server.protocol

import org.http4k.ai.mcp.stateless.Client
import org.http4k.ai.mcp.stateless.Client.Companion.NoOp
import org.http4k.ai.mcp.stateless.protocol.messages.McpJsonRpcMessage
import org.http4k.ai.mcp.stateless.protocol.messages.McpJsonRpcRequest
import org.http4k.core.Request

data class McpRequest(val message: McpJsonRpcRequest, val http: Request, val client: Client = NoOp)

sealed interface McpResponse {
    data class Ok(val message: McpJsonRpcMessage) : McpResponse
    data object Accepted : McpResponse
}

typealias McpHandler = (McpRequest) -> McpResponse

fun interface McpFilter : (McpHandler) -> McpHandler {
    companion object
}

val McpFilter.Companion.NoOp: McpFilter get() = { it }

fun McpFilter.then(next: McpHandler) = this(next)

fun McpFilter.then(next: McpFilter) = McpFilter { this(next(it)) }
