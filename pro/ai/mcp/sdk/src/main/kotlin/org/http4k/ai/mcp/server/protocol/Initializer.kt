/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.server.protocol

import org.http4k.ai.mcp.protocol.messages.McpInitialize
import org.http4k.core.Request

/**
 * Handles protocol traffic for client server handshaking and session initialization.
 */
interface Initializer {
    operator fun invoke(req: McpInitialize.Request.Params, http: Request): McpInitialize.Response.Result
}
