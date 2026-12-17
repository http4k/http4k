/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.server.protocol

import org.http4k.ai.mcp.Client
import org.http4k.ai.mcp.ResourceHandler
import org.http4k.ai.mcp.protocol.messages.McpResource
import org.http4k.ai.mcp.server.capability.ResourceCapability
import org.http4k.core.Request

/**
 * Handles protocol traffic for resources features and subscriptions.
 */
interface Resources : ObservableCapability<ResourceCapability>, ResourceHandler, Iterable<ResourceCapability> {

    fun listResources(req: McpResource.List.Request.Params, client: Client, http: Request): McpResource.List.Response.Result

    fun listTemplates(
        req: McpResource.ListTemplates.Request.Params,
        client: Client,
        http: Request
    ): McpResource.ListTemplates.Response.Result

    fun read(req: McpResource.Read.Request.Params, client: Client, http: Request): McpResource.Read.Response.Result
}
