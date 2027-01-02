/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.filter.stateless

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import io.opentelemetry.api.common.AttributeKey.valueKey
import io.opentelemetry.api.common.Value
import io.opentelemetry.sdk.trace.ReadableSpan
import org.http4k.ai.mcp.stateless.model.Content
import org.http4k.ai.mcp.stateless.protocol.messages.McpTool
import org.http4k.ai.mcp.stateless.util.McpJson
import org.http4k.ai.model.ToolName
import org.junit.jupiter.api.Test

class CallToolDetailSpanModifiersTest {

    private val span = recordingSpan()
    private val spanData get() = (span as ReadableSpan).toSpanData()

    @Test
    fun `the arguments are a structured object`() {
        val request = McpTool.Call.Request(
            McpTool.Call.Request.Params(ToolName.of("my-tool"), mapOf("city" to McpJson.string("London"), "days" to McpJson.number(3))),
            id = 1
        )
        CallToolDetailSpanModifiers(span, request.asMcpRequest())

        assertThat(
            spanData.attributes.get(valueKey("gen_ai.tool.call.arguments")),
            equalTo(Value.of(mapOf("city" to Value.of("London"), "days" to Value.of(3L))))
        )
    }

    @Test
    fun `the result carries its text as parts`() {
        val response = McpTool.Call.Response(
            McpTool.Call.Response.Result(content = listOf(Content.Text("hello"))),
            id = 1
        )
        CallToolDetailSpanModifiers(span, response.asMcpResponse())

        assertThat(
            spanData.attributes.get(valueKey("gen_ai.tool.call.result")),
            equalTo(Value.of(mapOf("parts" to Value.of(textPart("hello")))))
        )
    }

    @Test
    fun `the result carries its structured content as its value`() {
        val response = McpTool.Call.Response(
            McpTool.Call.Response.Result(
                content = listOf(Content.Text("""{"temp":21}""")),
                structuredContent = McpJson.obj("temp" to McpJson.number(21))
            ),
            id = 1
        )
        CallToolDetailSpanModifiers(span, response.asMcpResponse())

        assertThat(
            spanData.attributes.get(valueKey("gen_ai.tool.call.result")),
            equalTo(
                Value.of(
                    mapOf(
                        "value" to Value.of(mapOf("temp" to Value.of(21L))),
                        "parts" to Value.of(textPart("""{"temp":21}"""))
                    )
                )
            )
        )
    }

    @Test
    fun `no result attribute when response has neither content nor structured content`() {
        val response = McpTool.Call.Response(McpTool.Call.Response.Result(), id = 1)
        CallToolDetailSpanModifiers(span, response.asMcpResponse())

        assertThat(spanData.attributes.get(valueKey("gen_ai.tool.call.result")), equalTo(null))
    }

    private fun textPart(text: String) = Value.of(mapOf("type" to Value.of("text"), "content" to Value.of(text)))
}
