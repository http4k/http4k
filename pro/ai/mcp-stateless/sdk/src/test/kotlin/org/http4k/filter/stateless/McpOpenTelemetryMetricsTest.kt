/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.filter.stateless

import com.natpryce.hamkrest.absent
import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import com.natpryce.hamkrest.throws
import io.opentelemetry.api.common.AttributeKey.stringKey
import io.opentelemetry.api.common.Attributes
import io.opentelemetry.sdk.metrics.SdkMeterProvider
import io.opentelemetry.sdk.testing.exporter.InMemoryMetricReader
import org.http4k.ai.mcp.stateless.model.PromptName
import org.http4k.ai.mcp.stateless.protocol.ProtocolVersion.Companion.LATEST_VERSION
import org.http4k.ai.mcp.stateless.protocol.messages.McpJsonRpcEmptyResponse
import org.http4k.ai.mcp.stateless.protocol.messages.McpJsonRpcErrorResponse
import org.http4k.ai.mcp.stateless.protocol.messages.McpJsonRpcRequest
import org.http4k.ai.mcp.stateless.protocol.messages.McpPrompt
import org.http4k.ai.mcp.stateless.protocol.messages.McpTool
import org.http4k.ai.mcp.stateless.server.protocol.McpRequest
import org.http4k.ai.mcp.stateless.server.protocol.McpResponse
import org.http4k.ai.mcp.stateless.server.protocol.then
import org.http4k.ai.mcp.stateless.util.McpJson
import org.http4k.ai.model.ToolName
import org.http4k.core.Method.POST
import org.http4k.core.Request
import org.http4k.core.with
import org.http4k.jsonrpc.ErrorMessage
import org.http4k.lens.Header
import org.http4k.lens.stateless.MCP_PROTOCOL_VERSION
import org.http4k.util.TickingClock
import org.junit.jupiter.api.Test

class McpOpenTelemetryMetricsTest {

    private val reader = InMemoryMetricReader.create()
    private val meter = SdkMeterProvider.builder().registerMetricReader(reader).build().get("test")

    private val metrics = McpFilters.OpenTelemetryMetrics(meter = meter, clock = TickingClock())

    @Test
    fun `records the operation duration of a tool call`() {
        metrics.then { McpResponse.Ok(McpJsonRpcEmptyResponse(it.message.id)) }(mcpRequest(toolCall()))

        val metric = reader.collectAllMetrics().single()
        assertThat(metric.name, equalTo("mcp.server.operation.duration"))
        assertThat(metric.unit, equalTo("s"))

        val point = metric.histogramData.points.single()
        assertThat(point.count, equalTo(1L))
        assertThat(point.sum, equalTo(1.0))
        assertThat(
            point.boundaries,
            equalTo(listOf(0.01, 0.025, 0.05, 0.1, 0.25, 0.5, 1.0, 2.5, 5.0, 10.0, 30.0, 60.0, 120.0, 300.0))
        )
        assertThat(
            point.attributes, equalTo(
                Attributes.builder()
                    .put(stringKey("mcp.method.name"), "tools/call")
                    .put(stringKey("mcp.protocol.version"), LATEST_VERSION.value)
                    .put(stringKey("network.transport"), "tcp")
                    .put(stringKey("network.protocol.name"), "http")
                    .put(stringKey("network.protocol.version"), "1.1")
                    .put(stringKey("gen_ai.operation.name"), "execute_tool")
                    .put(stringKey("gen_ai.tool.name"), "test")
                    .build()
            )
        )
    }

    @Test
    fun `records the prompt name of a prompt get`() {
        val prompt = McpPrompt.Get.Request(McpPrompt.Get.Request.Params(PromptName.of("greet")), "1")

        metrics.then { McpResponse.Ok(McpJsonRpcEmptyResponse(it.message.id)) }(mcpRequest(prompt))

        assertThat(recordedAttributes().get(stringKey("gen_ai.prompt.name")), equalTo("greet"))
    }

    @Test
    fun `records the code of a JSON-RPC error`() {
        metrics.then { McpResponse.Ok(McpJsonRpcErrorResponse(it.message.id, ErrorMessage.InternalError)) }(mcpRequest(toolCall()))

        with(recordedAttributes()) {
            assertThat(get(stringKey("error.type")), equalTo("-32603"))
            assertThat(get(stringKey("rpc.status_code")), equalTo("-32603"))
        }
    }

    @Test
    fun `records a tool result that is an error`() {
        metrics.then {
            McpResponse.Ok(McpTool.Call.Response(McpTool.Call.Response.Result(isError = true), it.message.id))
        }(mcpRequest(toolCall()))

        with(recordedAttributes()) {
            assertThat(get(stringKey("error.type")), equalTo("_OTHER"))
            assertThat(get(stringKey("rpc.status_code")), absent())
        }
    }

    @Test
    fun `records a handler that throws, then rethrows`() {
        val handler = metrics.then { throw IllegalStateException("boom") }

        assertThat({ handler(mcpRequest(toolCall())) }, throws<IllegalStateException>())

        assertThat(recordedAttributes().get(stringKey("error.type")), equalTo("java.lang.IllegalStateException"))
    }

    private fun recordedAttributes() = reader.collectAllMetrics().single().histogramData.points.single().attributes

    private fun toolCall() = McpTool.Call.Request(McpTool.Call.Request.Params(ToolName.of("test")), "1")

    private fun mcpRequest(message: McpJsonRpcRequest) = McpRequest(
        message,
        with(McpJson) { Request(POST, "/mcp").json(message) }.with(Header.MCP_PROTOCOL_VERSION of LATEST_VERSION)
    )
}
