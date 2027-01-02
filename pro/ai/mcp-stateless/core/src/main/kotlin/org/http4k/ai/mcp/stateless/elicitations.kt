/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless

import org.http4k.ai.mcp.stateless.model.ElicitationAction
import org.http4k.ai.mcp.stateless.model.McpCapabilityLens
import org.http4k.ai.mcp.stateless.model.Meta
import org.http4k.ai.mcp.stateless.model.Meta.Companion.default
import org.http4k.ai.mcp.stateless.model.ProgressToken
import org.http4k.ai.mcp.stateless.util.McpJson
import org.http4k.ai.mcp.stateless.util.McpJson.obj
import org.http4k.ai.mcp.stateless.util.McpJson.string
import org.http4k.ai.mcp.stateless.util.McpNodeType
import org.http4k.core.Uri
import org.http4k.lens.ParamMeta.ObjectParam
import org.http4k.lens.stateless.McpLensTarget

sealed class ElicitationRequest : McpLensTarget {
    abstract val message: String
    abstract val progressToken: ProgressToken?

    data class Form(
        override val message: String,
        val requestedSchema: McpNodeType = obj(),
        override val progressToken: ProgressToken? = null
    ) : ElicitationRequest() {
        constructor(
            message: String,
            vararg outputs: McpCapabilityLens<ElicitationResponse.Ok, *>,
            progressToken: ProgressToken? = null
        ) : this(
            message,
            when {
                outputs.first().meta.paramMeta == ObjectParam -> when (outputs.size) {
                    1 -> outputs.first().toSchema()
                    else -> error("only one Object allowed in outputs")
                }

                else -> toSchema(outputs.toList())
            },
            progressToken
        )
    }

    data class Url(
        override val message: String,
        val url: Uri,
        override val progressToken: ProgressToken? = null
    ) : ElicitationRequest()
}

private fun toSchema(outputs: List<McpCapabilityLens<ElicitationResponse.Ok, *>>) = obj(
    "type" to string("object"),
    "properties" to obj(
        outputs.map { it.meta.name to it.toSchema() }.toList()
    ),
    "required" to McpJson.array(
        outputs.filter { it.meta.required }.map { string(it.meta.name) }
    )
)

sealed interface ElicitationResponse {
    data class Ok(
        val action: ElicitationAction,
        val content: McpNodeType = obj(),
        val _meta: Meta = default
    ) : ElicitationResponse, McpLensTarget

    data class Error(val message: String) : ElicitationResponse
}
