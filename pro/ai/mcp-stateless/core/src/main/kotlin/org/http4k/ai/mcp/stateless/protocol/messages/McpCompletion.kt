/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.protocol.messages

import org.http4k.ai.mcp.stateless.model.Completion
import org.http4k.ai.mcp.stateless.model.CompletionArgument
import org.http4k.ai.mcp.stateless.model.CompletionContext
import org.http4k.ai.mcp.stateless.model.Meta
import org.http4k.ai.mcp.stateless.model.Reference
import org.http4k.ai.mcp.stateless.model.ResultType
import org.http4k.ai.mcp.stateless.protocol.McpRpcMethod
import se.ansman.kotshi.JsonSerializable
import se.ansman.kotshi.PolymorphicLabel

object McpCompletion {

    @JsonSerializable
    @PolymorphicLabel("completion/complete")
    data class Request(override val params: Params, override val id: Any?, val jsonrpc: String = "2.0") : McpJsonRpcRequest() {
        override val method = McpRpcMethod.of("completion/complete")

        @JsonSerializable
        data class Params(
            val ref: Reference,
            val argument: CompletionArgument,
            val context: CompletionContext = CompletionContext(),
            override val _meta: Meta = Meta.default
        ) : HasMeta
    }

    @JsonSerializable
    data class Response(val result: Result, override val id: Any?, val jsonrpc: String = "2.0") : McpJsonRpcResponse {
        @JsonSerializable
        data class Result(
            val completion: Completion,
            val resultType: ResultType = ResultType.complete,
            override val _meta: Meta = Meta.default
        ) : HasMeta
    }
}
