/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.protocol.messages

import org.http4k.ai.mcp.stateless.model.CacheScope
import org.http4k.ai.mcp.stateless.model.Cursor
import org.http4k.ai.mcp.stateless.model.McpUri
import org.http4k.ai.mcp.stateless.model.Meta
import org.http4k.ai.mcp.stateless.model.ResultType
import org.http4k.ai.mcp.stateless.model.SkillEntry
import org.http4k.ai.mcp.stateless.model.TtlMs
import org.http4k.ai.mcp.stateless.protocol.McpRpcMethod.Companion.of
import org.http4k.ai.mcp.stateless.protocol.VersionedMcpEntity
import org.http4k.lens.stateless.MetaKey
import org.http4k.lens.stateless.serverInfo
import se.ansman.kotshi.JsonSerializable
import se.ansman.kotshi.PolymorphicLabel

const val SKILLS_EXTENSION = "io.modelcontextprotocol/skills"

/**
 * Messages of the `io.modelcontextprotocol/skills` extension (SEP-2640).
 */
object McpSkill {

    object List {

        @JsonSerializable
        @PolymorphicLabel("skills/list")
        data class Request(override val params: Params? = null, override val id: Any?, val jsonrpc: String = "2.0") :
            McpJsonRpcRequest() {
            override val method = of("skills/list")

            @JsonSerializable
            data class Params(
                override val cursor: Cursor? = null,
                override val _meta: Meta = Meta.default
            ) : PaginatedRequest, HasMeta
        }

        @JsonSerializable
        data class Response(val result: Result, override val id: Any?, val jsonrpc: String = "2.0") :
            McpJsonRpcResponse, HasServerInfo {
            override fun withServerInfo(info: VersionedMcpEntity) =
                copy(result = result.copy(_meta = MetaKey.serverInfo().toLens()(info, result._meta)))

            @JsonSerializable
            data class Result(
                val skills: kotlin.collections.List<SkillEntry>,
                override val nextCursor: Cursor? = null,
                override val ttlMs: TtlMs = TtlMs.of(0),
                override val cacheScope: CacheScope = CacheScope.public,
                val resultType: ResultType = ResultType.complete,
                override val _meta: Meta = Meta.default
            ) : PaginatedResponse, HasMeta, CacheableResult
        }
    }

    object Get {

        @JsonSerializable
        @PolymorphicLabel("skills/get")
        data class Request(override val params: Params, override val id: Any?, val jsonrpc: String = "2.0") :
            McpJsonRpcRequest() {
            override val method = of("skills/get")

            @JsonSerializable
            data class Params(val uri: McpUri, override val _meta: Meta = Meta.default) : HasMeta
        }

        @JsonSerializable
        data class Response(val result: Result, override val id: Any?, val jsonrpc: String = "2.0") :
            McpJsonRpcResponse, HasServerInfo {
            override fun withServerInfo(info: VersionedMcpEntity) =
                copy(result = result.copy(_meta = MetaKey.serverInfo().toLens()(info, result._meta)))

            @JsonSerializable
            data class Result(
                val skill: SkillEntry,
                override val ttlMs: TtlMs = TtlMs.of(0),
                override val cacheScope: CacheScope = CacheScope.public,
                val resultType: ResultType = ResultType.complete,
                override val _meta: Meta = Meta.default
            ) : HasMeta, CacheableResult
        }
    }
}
