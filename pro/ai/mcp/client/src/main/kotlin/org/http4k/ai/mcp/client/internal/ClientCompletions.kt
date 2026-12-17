/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.client.internal

import dev.forkhandles.result4k.flatMap
import dev.forkhandles.result4k.flatMapFailure
import dev.forkhandles.result4k.map
import org.http4k.ai.mcp.CompletionRequest
import org.http4k.ai.mcp.CompletionResponse
import org.http4k.ai.mcp.CompletionResponse.Ok
import org.http4k.ai.mcp.McpResult
import org.http4k.ai.mcp.client.McpClient
import org.http4k.ai.mcp.model.McpMessageId
import org.http4k.ai.mcp.model.Reference
import org.http4k.ai.mcp.protocol.messages.McpCompletion
import org.http4k.ai.mcp.util.McpNodeType
import java.time.Duration

internal class ClientCompletions(
    private val queueFor: (McpMessageId) -> Iterable<McpNodeType>,
    private val tidyUp: (McpMessageId) -> Unit,
    private val defaultTimeout: Duration,
    private val sender: McpRpcSender,
    private val id: () -> McpMessageId,
) : McpClient.Completions {
    override fun complete(ref: Reference, request: CompletionRequest, overrideDefaultTimeout: Duration?): McpResult<CompletionResponse> {
        val messageId = id()
        return sender(
            McpCompletion.Request(McpCompletion.Request.Params(ref, request.argument, request.context, request.meta), messageId),
            overrideDefaultTimeout ?: defaultTimeout,
            messageId
        )
            .map { reqId -> queueFor(reqId).also { tidyUp(reqId) } }
            .flatMap { it.first().asOrFailure<McpCompletion.Response.Result>() }
            .map { Ok(it.completion.values, it.completion.total, it.completion.hasMore) as CompletionResponse }
            .flatMapFailure { toCompletionErrorOrFailure(it) }
    }
}
