/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp

import org.http4k.ai.mcp.Client.Companion.NoOp
import org.http4k.ai.mcp.model.Meta
import org.http4k.ai.mcp.model.Meta.Companion.default
import org.http4k.ai.mcp.model.Resource
import org.http4k.core.Request
import org.http4k.core.Uri

/**
 * A resource handler is responsible for loading the content of a Resource
 */
typealias ResourceHandler = (ResourceRequest) -> ResourceResponse

fun interface ResourceFilter {
    operator fun invoke(handler: ResourceHandler): ResourceHandler
    companion object
}

val ResourceFilter.Companion.NoOp: ResourceFilter get() = ResourceFilter { it }

fun ResourceFilter.then(next: ResourceFilter): ResourceFilter = ResourceFilter { this(next(it)) }

fun ResourceFilter.then(next: ResourceHandler): ResourceHandler = this(next)

data class ResourceRequest(
    val uri: Uri,
    override val meta: Meta = default,
    val client: Client = NoOp,
    val connectRequest: Request? = null
) : CapabilityRequest

sealed interface ResourceResponse {
    data class Ok(val list: List<Resource.Content>, val meta: Meta = default) : ResourceResponse {
        constructor(vararg content: Resource.Content, meta: Meta = default) : this(content.toList(), meta)
    }

    data class Error(val message: String) : ResourceResponse
}
