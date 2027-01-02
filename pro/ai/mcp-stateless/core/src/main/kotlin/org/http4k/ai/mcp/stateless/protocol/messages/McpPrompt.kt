/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.protocol.messages

import org.http4k.ai.mcp.stateless.model.CacheScope
import org.http4k.ai.mcp.stateless.model.Icon
import org.http4k.ai.mcp.stateless.model.Message
import org.http4k.ai.mcp.stateless.model.Meta
import org.http4k.ai.mcp.stateless.model.PromptName
import org.http4k.ai.mcp.stateless.model.ResultType
import org.http4k.ai.mcp.stateless.model.TtlMs
import org.http4k.ai.mcp.stateless.protocol.McpRpcMethod.Companion.of
import se.ansman.kotshi.JsonSerializable
import se.ansman.kotshi.PolymorphicLabel

@JsonSerializable
data class McpPrompt(
    val name: PromptName,
    val description: String?,
    val title: String?,
    val arguments: kotlin.collections.List<Argument>,
    val icons: kotlin.collections.List<Icon>? = null
) {
    @JsonSerializable
    data class Argument(
        val name: String,
        val description: String? = null,
        val title: String? = null,
        val required: Boolean? = null
    )

    object Get {

        @JsonSerializable
        @PolymorphicLabel("prompts/get")
        data class Request(override val params: Params, override val id: Any?, val jsonrpc: String = "2.0") : McpJsonRpcRequest() {
            override val method = of("prompts/get")

            @JsonSerializable
            data class Params(
                val name: PromptName,
                val arguments: Map<String, String> = emptyMap(),
                override val inputResponses: Map<String, McpElicitation.Result>? = null,
                override val requestState: String? = null,
                override val _meta: Meta = Meta.default
            ) : HasMeta, HasInputResponses, HasMirroredName {
                override fun mirroredName() = name.value
            }
        }

        @JsonSerializable
        data class Response(val result: Result, override val id: Any?, val jsonrpc: String = "2.0") : McpJsonRpcResponse {
            @JsonSerializable
            data class Result(
                val messages: kotlin.collections.List<Message>,
                val description: String? = null,
                override val resultType: ResultType = ResultType.complete,
                override val inputRequests: Map<String, InputRequest>? = null,
                override val requestState: String? = null,
                override val ttlMs: TtlMs = TtlMs.of(0),
                override val cacheScope: CacheScope = CacheScope.public,
                override val _meta: Meta = Meta.default
            ) : HasMeta, HasInputRequired, CacheableResult
        }
    }

    object List {

        @JsonSerializable
        @PolymorphicLabel("prompts/list")
        data class Request(override val params: Params? = null, override val id: Any?, val jsonrpc: String = "2.0") : McpJsonRpcRequest() {
            override val method = of("prompts/list")

            @JsonSerializable
            data class Params(
                override val _meta: Meta = Meta.default
            ) : HasMeta
        }

        @JsonSerializable
        data class Response(val result: Result, override val id: Any?, val jsonrpc: String = "2.0") : McpJsonRpcResponse {
            @JsonSerializable
            data class Result(
                val prompts: kotlin.collections.List<McpPrompt>,
                override val ttlMs: TtlMs = TtlMs.of(0),
                override val cacheScope: CacheScope = CacheScope.public,
                val resultType: ResultType = ResultType.complete,
                override val _meta: Meta = Meta.default
            ) : HasMeta, CacheableResult
        }

        object Changed {
            @JsonSerializable
            @PolymorphicLabel("notifications/prompts/list_changed")
            data class Notification(override val params: Params? = null, override val id: Any? = null, val jsonrpc: String = "2.0") : McpJsonRpcRequest() {
                override val method = of("notifications/prompts/list_changed")

                @JsonSerializable
                data class Params(override val _meta: Meta = Meta.default) : HasMeta
            }
        }
    }
}
