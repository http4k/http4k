/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.server.protocol

import org.http4k.ai.mcp.stateless.protocol.McpExtension
import org.http4k.ai.mcp.stateless.protocol.McpRpcMethod

interface McpServerExtension : McpExtension, McpHandler {
    val methods: Set<McpRpcMethod>
}

fun List<McpServerExtension>.claiming(method: McpRpcMethod) = firstOrNull { method in it.methods }
