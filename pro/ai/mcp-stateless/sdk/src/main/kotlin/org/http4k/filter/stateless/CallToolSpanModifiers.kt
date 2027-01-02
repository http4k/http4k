/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.filter.stateless

import io.opentelemetry.api.trace.Span
import io.opentelemetry.api.trace.StatusCode
import org.http4k.ai.mcp.stateless.protocol.messages.McpTool
import org.http4k.ai.mcp.stateless.server.protocol.McpRequest
import org.http4k.ai.mcp.stateless.server.protocol.McpResponse

object CallToolSpanModifiers : McpOpenTelemetrySpanModifier {
    override operator fun invoke(sb: Span, request: McpRequest) {
        if (request.message is McpTool.Call.Request) {
            sb.setAllAttributes(request.message.targetAttributes())
        }
    }

    override operator fun invoke(sb: Span, response: McpResponse) {
        if (response.isToolError()) {
            sb.setStatus(StatusCode.ERROR)
            sb.setAllAttributes(response.errorAttributes())
        }
    }
}
