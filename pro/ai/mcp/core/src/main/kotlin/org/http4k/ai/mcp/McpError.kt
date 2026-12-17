/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp

import org.http4k.core.Response
import org.http4k.jsonrpc.ErrorMessage

/**
 * Sealed type encapsulating the known failure modes of MCP clients
 */
sealed interface McpError {

    /**
     * Standard error returned within the MCP protocol
     */
    data class Protocol(val error: ErrorMessage) : McpError

    /**
     * HTTP error, most commonly thrown during sending of a request
     */
    data class Http(val response: Response) : McpError

    /**
     * It's a timeout when waiting for a response to complete
     */
    data object Timeout : McpError

    /**
     * Unexpected error
     */
    data class Internal(val cause: Exception) : McpError
}
