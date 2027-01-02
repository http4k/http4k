/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.model

import org.http4k.ai.mcp.stateless.util.McpJson
import org.http4k.ai.mcp.stateless.util.McpNodeType
import org.http4k.lens.Meta
import org.http4k.lens.ParamMeta
import org.http4k.lens.ParamMeta.ArrayParam
import org.http4k.lens.ParamMeta.EnumParam
import org.http4k.lens.ParamMeta.ObjectParam

fun Meta.toSchema() = paramMeta.toSchema(description, metadata)

fun ParamMeta.toSchema(description: String?, metadata: Map<String, Any>): McpNodeType = McpJson.asJsonObject(
    when (this) {
        is ArrayParam, ObjectParam -> mapOf(
            "type" to this.description,
            "items" to (this as ArrayParam).itemType().toSchema(null, emptyMap()),
            "description" to description,
        ) + metadata

        is EnumParam<*> -> mapOf(
            "type" to this.description,
            "enum" to clz.java.enumConstants?.map { it.name },
            "description" to description,
        ) + metadata

        else -> mapOf(
            "type" to this.description,
            "description" to description,
        ) + metadata
    }
)
