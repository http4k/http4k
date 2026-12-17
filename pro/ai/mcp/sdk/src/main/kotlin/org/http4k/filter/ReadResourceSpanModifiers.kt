/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.filter

import io.opentelemetry.api.trace.Span
import org.http4k.ai.mcp.protocol.messages.McpResource
import org.http4k.ai.mcp.server.protocol.McpRequest

object ReadResourceSpanModifiers : McpOpenTelemetrySpanModifier {
    override operator fun invoke(sb: Span, request: McpRequest) {
        if (request.message is McpResource.Read.Request) {
            sb.setAttribute("gen_ai.operation.name", "read_resource")
            sb.setAttribute("mcp.resource.uri", request.message.params.uri.toString())
        }
    }
}
