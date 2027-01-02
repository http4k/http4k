/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.filter.stateless

import io.opentelemetry.api.trace.Span
import org.http4k.ai.mcp.stateless.server.protocol.McpRequest
import org.http4k.ai.mcp.stateless.server.protocol.McpResponse

interface McpOpenTelemetrySpanModifier {
    operator fun invoke(sb: Span, request: McpRequest) {}
    operator fun invoke(sb: Span, response: McpResponse) {}
}
