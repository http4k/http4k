/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless

import org.http4k.ai.mcp.stateless.Client.Companion.NoOp
import org.http4k.ai.mcp.stateless.model.Content
import org.http4k.ai.mcp.stateless.model.Content.Text
import org.http4k.ai.mcp.stateless.model.Meta
import org.http4k.ai.mcp.stateless.model.Meta.Companion.default
import org.http4k.ai.mcp.stateless.util.McpJson
import org.http4k.ai.mcp.stateless.util.McpNodeType
import org.http4k.core.Request
import org.http4k.lens.stateless.McpLensTarget

/**
 * A tool handler invokes a tool with an input and returns a response
 */
typealias ToolHandler = (ToolRequest) -> ToolResponse

fun interface ToolFilter {
    operator fun invoke(handler: ToolHandler): ToolHandler

    companion object
}

val ToolFilter.Companion.NoOp: ToolFilter get() = ToolFilter { it }

fun ToolFilter.then(next: ToolFilter): ToolFilter = ToolFilter { this(next(it)) }

fun ToolFilter.then(next: ToolHandler): ToolHandler = this(next)

data class ToolRequest(
    val args: Map<String, Any> = emptyMap(),
    val meta: Meta = default,
    val client: Client = NoOp,
    val connectRequest: Request? = null,
    val inputResponses: Map<String, ElicitationResponse> = emptyMap(),
    val requestState: String? = null,
) :
    McpLensTarget,
    Map<String, Any> by args

sealed interface ToolResponse {
    val meta: Meta

    data class Ok(
        val content: List<Content>? = null,
        val structuredContent: McpNodeType? = null,
        override val meta: Meta = default
    ) : ToolResponse, McpLensTarget {
        constructor(structuredContent: McpNodeType, meta: Meta = default) : this(
            listOf(Text(McpJson.asFormatString(structuredContent))), structuredContent, meta
        )

        constructor(vararg content: Content, meta: Meta = default) : this(content.toList(), null, meta)
        constructor(vararg content: String, meta: Meta = default) : this(content.map(::Text).toList(), null, meta)
    }

    data class Error(
        val content: List<Content>? = null,
        val structuredContent: McpNodeType? = null,
        override val meta: Meta = default
    ) : ToolResponse {
        constructor(message: String, meta: Meta = default) : this(listOf(Text(message)), null, meta)
    }

    data class InputRequired(
        val inputRequests: Map<String, ElicitationRequest>,
        val requestState: String? = null,
        override val meta: Meta = default
    ) : ToolResponse

    data class Task(
        val task: org.http4k.ai.mcp.stateless.model.Task,
        override val meta: Meta = default
    ) : ToolResponse
}
