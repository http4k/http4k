/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.filter.stateless

import io.opentelemetry.api.common.AttributeKey.valueKey
import io.opentelemetry.api.common.Value
import io.opentelemetry.api.trace.Span
import org.http4k.ai.mcp.stateless.protocol.messages.McpPrompt
import org.http4k.ai.mcp.stateless.server.protocol.McpRequest

/**
 * Opt-in span modifiers that capture prompt arguments and result messages.
 */
object GetPromptDetailSpanModifiers : McpOpenTelemetrySpanModifier {
    override operator fun invoke(sb: Span, request: McpRequest) {
        if (request.message is McpPrompt.Get.Request) {
            sb.setAttribute(
                valueKey("gen_ai.prompt.variables"),
                Value.of(request.message.params.arguments.mapValues { Value.of(it.value) })
            )
        }
    }
}
