/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.protocol.messages

import org.http4k.ai.mcp.stateless.model.LogLevel
import org.http4k.ai.mcp.stateless.model.Meta
import org.http4k.ai.mcp.stateless.protocol.McpRpcMethod
import org.http4k.ai.mcp.stateless.util.McpNodeType
import se.ansman.kotshi.JsonSerializable
import se.ansman.kotshi.PolymorphicLabel

object McpLogging {
    object LoggingMessage {

        @JsonSerializable
        @PolymorphicLabel("notifications/message")
        data class Notification(override val params: Params, override val id: Any? = null, val jsonrpc: String = "2.0") : McpJsonRpcRequest() {
            override val method = McpRpcMethod.of("notifications/message")

            @JsonSerializable
            data class Params(
                val data: McpNodeType,
                val level: LogLevel,
                val logger: String? = null,
                override val _meta: Meta = Meta.default
            ) : HasMeta
        }
    }
}
