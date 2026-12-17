/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.model.apps

import org.http4k.ai.mcp.model.MetaField
import org.http4k.core.Uri
import se.ansman.kotshi.JsonSerializable

@JsonSerializable
data class McpAppMeta(
    val resourceUri: Uri? = null,
    val visibility: List<McpAppVisibility>? = null
) {
    companion object : MetaField<McpAppMeta>("ui")
}
