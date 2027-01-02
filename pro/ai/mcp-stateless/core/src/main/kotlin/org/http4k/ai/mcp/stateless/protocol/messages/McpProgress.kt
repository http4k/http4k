/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.protocol.messages

import org.http4k.ai.mcp.stateless.model.Meta
import org.http4k.ai.mcp.stateless.model.ProgressToken
import org.http4k.ai.mcp.stateless.protocol.McpRpcMethod.Companion.of
import se.ansman.kotshi.JsonSerializable
import se.ansman.kotshi.PolymorphicLabel

object McpProgress {

    @JsonSerializable
    @PolymorphicLabel("notifications/progress")
    data class Notification(override val params: Params, override val id: Any? = null, val jsonrpc: String = "2.0") : McpJsonRpcRequest() {
        override val method = of("notifications/progress")

        @JsonSerializable
        data class Params(
            val progressToken: ProgressToken,
            val progress: Int,
            val total: Double?,
            val description: String?,
            override val _meta: Meta = Meta.default
        ) : HasMeta
    }
}
