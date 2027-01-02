/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.model

import org.http4k.ai.mcp.stateless.ToolResponse.Ok
import org.http4k.ai.mcp.stateless.util.ConfigurableMcpJson
import org.http4k.ai.mcp.stateless.util.McpNodeType
import org.http4k.lens.LensGet
import org.http4k.lens.Meta
import org.http4k.lens.ParamMeta.ObjectParam

class ToolOutputLensBuilder<OUT : Any>(
    private val json: ConfigurableMcpJson,
    internal val get: LensGet<Ok, OUT>,
    private val toSchema: McpCapabilityLens<Ok, *>.() -> McpNodeType
) {
    // 2026-07-28: a structured tool result carries both structuredContent and its text rendering.
    fun toLens(
        description: String? = null,
        metadata: Map<String, Any> = emptyMap()
    ) = McpCapabilityLens(
        Meta(true, "toolResponse", ObjectParam, "response", description, metadata),
        { get("response")(it).first() },
        { value, target ->
            target.copy(
                structuredContent = json.asJsonObject(value),
                content = listOf(Content.Text(json.asFormatString(value)))
            )
        },
        { toSchema(it) }
    )
}
