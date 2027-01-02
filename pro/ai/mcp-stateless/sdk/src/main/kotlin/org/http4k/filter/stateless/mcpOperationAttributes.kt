/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.filter.stateless

import io.opentelemetry.api.common.AttributeKey.stringKey
import io.opentelemetry.api.common.Attributes
import org.http4k.ai.mcp.stateless.protocol.messages.McpJsonRpcErrorResponse
import org.http4k.ai.mcp.stateless.protocol.messages.McpJsonRpcRequest
import org.http4k.ai.mcp.stateless.protocol.messages.McpPrompt
import org.http4k.ai.mcp.stateless.protocol.messages.McpTool
import org.http4k.ai.mcp.stateless.server.protocol.McpRequest
import org.http4k.ai.mcp.stateless.server.protocol.McpResponse
import org.http4k.ai.mcp.stateless.util.errorCode
import org.http4k.lens.Header
import org.http4k.lens.stateless.MCP_PROTOCOL_VERSION

internal val ERROR_TYPE = stringKey("error.type")
internal val RPC_STATUS_CODE = stringKey("rpc.status_code")

internal fun McpRequest.operationAttributes(): Attributes = Attributes.builder()
    .put(stringKey("mcp.method.name"), message.method.value)
    .put(stringKey("mcp.protocol.version"), Header.MCP_PROTOCOL_VERSION(http).value)
    .put(stringKey("network.transport"), "tcp")
    .put(stringKey("network.protocol.name"), "http")
    .put(stringKey("network.protocol.version"), http.version.substringAfter("/"))
    .build()

internal fun McpJsonRpcRequest.targetAttributes(): Attributes = when (this) {
    is McpTool.Call.Request -> Attributes.of(
        stringKey("gen_ai.operation.name"), "execute_tool",
        stringKey("gen_ai.tool.name"), params.name.value
    )

    is McpPrompt.Get.Request -> Attributes.of(stringKey("gen_ai.prompt.name"), params.name.value)

    else -> Attributes.empty()
}

internal fun McpResponse.jsonRpcError() =
    ((this as? McpResponse.Ok)?.message as? McpJsonRpcErrorResponse)?.error

internal fun McpResponse.isToolError() =
    this is McpResponse.Ok && message is McpTool.Call.Response && message.result.isError == true

internal fun McpResponse.errorAttributes(): Attributes =
    jsonRpcError()?.errorCode()?.toString()?.let { Attributes.of(ERROR_TYPE, it, RPC_STATUS_CODE, it) }
        ?: if (isToolError()) Attributes.of(ERROR_TYPE, "_OTHER") else Attributes.empty()
