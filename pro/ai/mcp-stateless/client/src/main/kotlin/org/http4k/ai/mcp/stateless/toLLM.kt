/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless

import dev.forkhandles.result4k.Failure
import dev.forkhandles.result4k.Success
import org.http4k.ai.llm.LLMError
import org.http4k.ai.llm.LLMError.Custom
import org.http4k.ai.llm.LLMError.Http
import org.http4k.ai.llm.LLMError.Internal
import org.http4k.ai.llm.LLMError.Timeout
import org.http4k.ai.llm.LLMResult
import org.http4k.ai.llm.model.Message.ToolResult
import org.http4k.ai.llm.tools.ToolRequest
import org.http4k.ai.llm.tools.ToolResponse
import org.http4k.ai.mcp.stateless.McpError.Protocol
import org.http4k.ai.mcp.stateless.ToolResponse.Error
import org.http4k.ai.mcp.stateless.ToolResponse.Ok
import org.http4k.ai.mcp.stateless.model.Content

fun McpError.toLLM(): LLMError = when (this) {
    is McpError.Http -> Http(response)
    is McpError.Internal -> Internal(cause)
    is Protocol -> Custom(error)
    is McpError.Timeout -> Timeout
    is McpError.Skill -> Custom(mismatch)
}

fun org.http4k.ai.mcp.stateless.ToolResponse.toLLM(request: ToolRequest): LLMResult<ToolResponse> = when (this) {
    is Ok -> Success(
        ToolResponse((content ?: emptyList())
            .filterIsInstance<Content.Text>()
            .map { ToolResult(request.id, request.name, it.text) }
            .first())
    )

    is Error -> Failure(Custom(content))

    else -> Failure(Custom("Response cannot be converted to LLM response"))
}
