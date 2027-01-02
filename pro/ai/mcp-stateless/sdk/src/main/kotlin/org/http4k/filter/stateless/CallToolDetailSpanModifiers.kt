/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.filter.stateless

import io.opentelemetry.api.common.AttributeKey.valueKey
import io.opentelemetry.api.common.Value
import io.opentelemetry.api.trace.Span
import org.http4k.ai.mcp.stateless.model.Content
import org.http4k.ai.mcp.stateless.protocol.messages.McpTool
import org.http4k.ai.mcp.stateless.server.protocol.McpRequest
import org.http4k.ai.mcp.stateless.server.protocol.McpResponse
import org.http4k.ai.mcp.stateless.util.McpJson

/**
 * Opt-in span modifiers that capture tool call arguments and results.
 */
object CallToolDetailSpanModifiers : McpOpenTelemetrySpanModifier {
    override operator fun invoke(sb: Span, request: McpRequest) {
        if (request.message is McpTool.Call.Request) {
            sb.setAttribute(
                valueKey("gen_ai.tool.call.arguments"),
                Value.of(request.message.params.arguments.mapValues { McpJson.asJsonObject(it.value).toOtelValue() })
            )
        }
    }

    override operator fun invoke(sb: Span, response: McpResponse) {
        if (response is McpResponse.Ok && response.message is McpTool.Call.Response) {
            response.message.result.toOtelResult()?.let { sb.setAttribute(valueKey("gen_ai.tool.call.result"), it) }
        }
    }
}

// GenAI's tool call result: the structured content as its value, the content blocks as message parts
private fun McpTool.Call.Response.Result.toOtelResult() =
    listOfNotNull(
        structuredContent?.let { "value" to it.toOtelValue() },
        content?.takeIf { it.isNotEmpty() }?.let { "parts" to Value.of(it.map(::toPart)) }
    ).takeIf { it.isNotEmpty() }?.let { Value.of(it.toMap()) }

private fun toPart(content: Content): Value<*> = when (content) {
    is Content.Text -> Value.of(mapOf("type" to Value.of("text"), "content" to Value.of(content.text)))
    else -> McpJson.asJsonObject(content).toOtelValue()
}
