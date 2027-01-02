/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.server.protocol

import org.http4k.ai.mcp.stateless.Client
import org.http4k.ai.mcp.stateless.CompletionHandler
import org.http4k.ai.mcp.stateless.model.Reference
import org.http4k.ai.mcp.stateless.protocol.messages.McpCompletion
import org.http4k.ai.mcp.stateless.server.capability.CompletionCapability
import org.http4k.core.Request

interface Completions : (Reference) -> CompletionHandler, Iterable<CompletionCapability> {
    fun complete(mcp: McpCompletion.Request.Params, client: Client, http: Request): McpCompletion.Response.Result
}
