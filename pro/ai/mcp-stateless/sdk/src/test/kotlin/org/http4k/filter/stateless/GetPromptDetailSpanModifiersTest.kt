/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.filter.stateless

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import io.opentelemetry.api.common.AttributeKey.stringKey
import io.opentelemetry.api.common.AttributeKey.valueKey
import io.opentelemetry.api.common.Value
import io.opentelemetry.sdk.trace.ReadableSpan
import org.http4k.ai.mcp.stateless.model.PromptName
import org.http4k.ai.mcp.stateless.protocol.messages.McpPrompt
import org.junit.jupiter.api.Test

class GetPromptDetailSpanModifiersTest {

    private val span = recordingSpan()
    private val spanData get() = (span as ReadableSpan).toSpanData()

    @Test
    fun `the prompt arguments are one structured variables attribute`() {
        val request = McpPrompt.Get.Request(
            McpPrompt.Get.Request.Params(PromptName.of("my-prompt"), mapOf("city" to "London", "language" to "French")),
            id = 1
        )
        GetPromptDetailSpanModifiers(span, request.asMcpRequest())

        assertThat(
            spanData.attributes.get(valueKey("gen_ai.prompt.variables")),
            equalTo(Value.of(mapOf("city" to Value.of("London"), "language" to Value.of("French"))))
        )
        assertThat(spanData.attributes.get(stringKey("gen_ai.prompt.variable.city")), equalTo(null))
    }
}
