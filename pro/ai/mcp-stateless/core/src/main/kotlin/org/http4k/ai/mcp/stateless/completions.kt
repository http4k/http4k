/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless

import org.http4k.ai.mcp.stateless.Client.Companion.NoOp
import org.http4k.ai.mcp.stateless.model.CompletionArgument
import org.http4k.ai.mcp.stateless.model.CompletionContext
import org.http4k.ai.mcp.stateless.model.Meta
import org.http4k.ai.mcp.stateless.model.Meta.Companion.default
import org.http4k.core.Request

/**
 * A CompletionHandler is a function which creates a Completion from a set of inputs
 */
typealias CompletionHandler = (CompletionRequest) -> CompletionResponse

fun interface CompletionFilter {
    operator fun invoke(handler: CompletionHandler): CompletionHandler

    companion object
}

val CompletionFilter.Companion.NoOp: CompletionFilter get() = CompletionFilter { it }

fun CompletionFilter.then(next: CompletionFilter): CompletionFilter = CompletionFilter { this(next(it)) }

fun CompletionFilter.then(next: CompletionHandler): CompletionHandler = this(next)

data class CompletionRequest(
    val argument: CompletionArgument,
    val context: CompletionContext = CompletionContext(),
    val meta: Meta = default,
    val client: Client = NoOp,
    val connectRequest: Request? = null
) {
    constructor(
        name: String,
        value: String,
        context: CompletionContext = CompletionContext(),
        meta: Meta = default,
        client: Client = NoOp,
        connectRequest: Request? = null
    ) : this(CompletionArgument(name, value), context, meta, client, connectRequest)
}

sealed interface CompletionResponse {
    val meta: Meta

    data class Ok(
        val values: List<String>,
        val total: Int? = null,
        val hasMore: Boolean? = null,
        override val meta: Meta = default
    ) : CompletionResponse

    data class Error(val message: String, override val meta: Meta = default) : CompletionResponse
}
