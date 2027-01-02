/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.protocol

import org.http4k.jsonrpc.ErrorMessage

class McpException(val error: ErrorMessage, cause: Throwable? = null) : Exception(error.message, cause)
