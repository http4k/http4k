/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.filter.stateless

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import io.opentelemetry.api.common.AttributeKey
import io.opentelemetry.api.trace.Span
import io.opentelemetry.api.trace.SpanId
import io.opentelemetry.api.trace.SpanKind
import io.opentelemetry.api.trace.StatusCode
import io.opentelemetry.api.trace.propagation.W3CTraceContextPropagator
import io.opentelemetry.context.propagation.ContextPropagators
import io.opentelemetry.extension.trace.propagation.B3Propagator
import io.opentelemetry.sdk.OpenTelemetrySdk
import io.opentelemetry.sdk.testing.exporter.InMemorySpanExporter
import io.opentelemetry.sdk.trace.ReadableSpan
import io.opentelemetry.sdk.trace.SdkTracerProvider
import io.opentelemetry.sdk.trace.data.SpanData
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor
import org.http4k.ai.mcp.stateless.model.Meta
import org.http4k.ai.mcp.stateless.protocol.ProtocolVersion
import org.http4k.ai.mcp.stateless.protocol.messages.McpJsonRpcEmptyResponse
import org.http4k.ai.mcp.stateless.protocol.messages.McpJsonRpcErrorResponse
import org.http4k.ai.mcp.stateless.protocol.messages.McpTool
import org.http4k.ai.mcp.stateless.server.protocol.McpRequest
import org.http4k.ai.mcp.stateless.server.protocol.McpResponse
import org.http4k.ai.mcp.stateless.server.protocol.then
import org.http4k.ai.mcp.stateless.util.McpJson
import org.http4k.ai.mcp.stateless.util.McpJson.asJsonObject
import org.http4k.ai.model.ToolName
import org.http4k.core.Method.POST
import org.http4k.core.PolyHandler
import org.http4k.core.Request
import org.http4k.core.RequestSource
import org.http4k.core.Response
import org.http4k.core.Status.Companion.OK
import org.http4k.core.then
import org.http4k.core.with
import org.http4k.filter.OpenTelemetryTracing
import org.http4k.filter.PolyFilters
import org.http4k.format.MoshiObject
import org.http4k.jsonrpc.ErrorMessage
import org.http4k.lens.Header
import org.http4k.lens.stateless.MCP_PROTOCOL_VERSION
import org.junit.jupiter.api.Test

class McpOpenTelemetryTracingTest {

    private val spanExporter = InMemorySpanExporter.create()

    private val openTelemetry = OpenTelemetrySdk.builder()
        .setTracerProvider(
            SdkTracerProvider.builder()
                .addSpanProcessor(SimpleSpanProcessor.create(spanExporter))
                .build()
        )
        .setPropagators(ContextPropagators.create(B3Propagator.injectingMultiHeaders()))
        .build()

    @Test
    fun `creates span with MCP attributes for successful request`() {
        val filter = McpFilters.OpenTelemetryTracing(openTelemetry = openTelemetry)

        var capturedSpan: SpanData? = null

        val handler = filter.then {
            capturedSpan = (Span.current() as ReadableSpan).toSpanData()
            McpResponse.Ok(McpJsonRpcEmptyResponse(it.message.id))
        }

        handler(mcpRequest())

        with(capturedSpan!!) {
            assertThat(name, equalTo("tools/call test"))
            assertThat(kind, equalTo(SpanKind.SERVER))
            assertThat(attributes.get(AttributeKey.stringKey("mcp.method.name")), equalTo("tools/call"))
            assertThat(attributes.get(AttributeKey.stringKey("jsonrpc.request.id")), equalTo("1"))
            assertThat(
                attributes.get(AttributeKey.stringKey("mcp.protocol.version")),
                equalTo(ProtocolVersion.LATEST_VERSION.value)
            )
        }
    }

    @Test
    fun `sets error status when handler throws`() {
        val filter = McpFilters.OpenTelemetryTracing(openTelemetry = openTelemetry)

        val handler = filter.then { throw IllegalStateException("boom") }

        runCatching { handler(mcpRequest()) }

        val span = spanExporter.finishedSpanItems.single()
        assertThat(span.status.statusCode, equalTo(StatusCode.ERROR))
        assertThat(
            span.attributes.get(AttributeKey.stringKey("error.type")),
            equalTo("java.lang.IllegalStateException")
        )
    }

    @Test
    fun `sets error status when response is JSON-RPC error`() {
        val filter = McpFilters.OpenTelemetryTracing(openTelemetry = openTelemetry)

        val handler = filter.then {
            McpResponse.Ok(McpJsonRpcErrorResponse(it.message.id, ErrorMessage.InternalError))
        }

        handler(mcpRequest())

        val span = spanExporter.finishedSpanItems.single()
        assertThat(span.status.statusCode, equalTo(StatusCode.ERROR))
        assertThat(span.status.description, equalTo("Internal error"))
        assertThat(span.attributes.get(AttributeKey.stringKey("error.type")), equalTo("-32603"))
        assertThat(span.attributes.get(AttributeKey.stringKey("rpc.status_code")), equalTo("-32603"))
    }

    @Test
    fun `a caller-fault JSON-RPC error is recorded but is not a span error`() {
        val filter = McpFilters.OpenTelemetryTracing(openTelemetry = openTelemetry)

        val handler = filter.then {
            McpResponse.Ok(McpJsonRpcErrorResponse(it.message.id, ErrorMessage.InvalidParams))
        }

        handler(mcpRequest())

        val span = spanExporter.finishedSpanItems.single()
        assertThat(span.status.statusCode, equalTo(StatusCode.UNSET))
        assertThat(span.attributes.get(AttributeKey.stringKey("error.type")), equalTo("-32602"))
        assertThat(span.attributes.get(AttributeKey.stringKey("rpc.status_code")), equalTo("-32602"))
    }

    @Test
    fun `records the transport and the client`() {
        val filter = McpFilters.OpenTelemetryTracing(openTelemetry = openTelemetry)

        val handler = filter.then { McpResponse.Ok(McpJsonRpcEmptyResponse(it.message.id)) }

        handler(mcpRequest(http = Request(POST, "/mcp").source(RequestSource("10.0.0.7", 51234))))

        with(spanExporter.finishedSpanItems.single().attributes) {
            assertThat(get(AttributeKey.stringKey("network.transport")), equalTo("tcp"))
            assertThat(get(AttributeKey.stringKey("network.protocol.name")), equalTo("http"))
            assertThat(get(AttributeKey.stringKey("network.protocol.version")), equalTo("1.1"))
            assertThat(get(AttributeKey.stringKey("client.address")), equalTo("10.0.0.7"))
            assertThat(get(AttributeKey.longKey("client.port")), equalTo(51234L))
        }
    }

    @Test
    fun `links to transport span when present`() {
        val mcpHandler =
            McpFilters.OpenTelemetryTracing(openTelemetry = openTelemetry).then { McpResponse.Ok(McpJsonRpcEmptyResponse(it.message.id)) }

        val poly = PolyFilters.OpenTelemetryTracing(openTelemetry).then(
            PolyHandler(http = { req ->
                mcpHandler(mcpRequest(http = req))
                Response(OK)
            })
        )

        poly.http!!(Request(POST, "/mcp"))

        val spans = spanExporter.finishedSpanItems
        assertThat(spans.size, equalTo(2))

        val transportSpan = spans.first { it.kind == SpanKind.SERVER && it.name != "tools/call test" }
        val mcpSpan = spans.first { it.name == "tools/call test" }

        assertThat(mcpSpan.links.size, equalTo(1))
        assertThat(mcpSpan.links.first().spanContext.traceId, equalTo(transportSpan.spanContext.traceId))
        assertThat(mcpSpan.links.first().spanContext.spanId, equalTo(transportSpan.spanContext.spanId))
        assertThat(mcpSpan.parentSpanId, equalTo(SpanId.getInvalid()))
    }

    @Test
    fun `extracts trace context from _meta`() {
        val w3cOpenTelemetry = OpenTelemetrySdk.builder()
            .setTracerProvider(
                SdkTracerProvider.builder()
                    .addSpanProcessor(SimpleSpanProcessor.create(spanExporter))
                    .build()
            )
            .setPropagators(ContextPropagators.create(W3CTraceContextPropagator.getInstance()))
            .build()

        val filter = McpFilters.OpenTelemetryTracing(openTelemetry = w3cOpenTelemetry)

        val handler = filter.then { McpResponse.Ok(McpJsonRpcEmptyResponse(it.message.id)) }

        val parentTraceId = "0af7651916cd43dd8448eb211c80319c"
        val parentSpanId = "b7ad6b7169203331"

        val meta = Meta(MoshiObject(
            "traceparent" to asJsonObject("00-$parentTraceId-$parentSpanId-01"),
            "tracestate" to asJsonObject("congo=t61rcWkgMzE")
        ))
        val message = McpTool.Call.Request(McpTool.Call.Request.Params(ToolName.of("test"), _meta = meta), "1")

        handler(mcpRequest(message = message))

        val span = spanExporter.finishedSpanItems.single()
        assertThat(span.spanContext.traceId, equalTo(parentTraceId))
        assertThat(span.parentSpanId, equalTo(parentSpanId))
    }

    @Test
    fun `has no parent when _meta has no trace context`() {
        val w3cOpenTelemetry = OpenTelemetrySdk.builder()
            .setTracerProvider(
                SdkTracerProvider.builder()
                    .addSpanProcessor(SimpleSpanProcessor.create(spanExporter))
                    .build()
            )
            .setPropagators(ContextPropagators.create(W3CTraceContextPropagator.getInstance()))
            .build()

        val filter = McpFilters.OpenTelemetryTracing(openTelemetry = w3cOpenTelemetry)

        val handler = filter.then { McpResponse.Ok(McpJsonRpcEmptyResponse(it.message.id)) }

        handler(mcpRequest())

        val span = spanExporter.finishedSpanItems.single()
        assertThat(span.parentSpanId, equalTo(SpanId.getInvalid()))
    }

    @Test
    fun `supports custom span modifiers for the same method`() {
        val filter = McpFilters.OpenTelemetryTracing(
            openTelemetry = openTelemetry,
            spanModifiers = listOf(
                spanModifier("request-attr-key-1" to "request-attr-value-1", "response-attr-key-1" to "response-attr-value-1"),
                spanModifier("request-attr-key-2" to "request-attr-value-2", "response-attr-key-2" to "response-attr-value-2"),
            )
        )
        val handler = filter.then {
            McpResponse.Ok(McpJsonRpcEmptyResponse(it.message.id))
        }

        handler(mcpRequest())

        val capturedSpan = spanExporter.finishedSpanItems.single()
        with(capturedSpan!!) {
            assertThat(attributes.get(AttributeKey.stringKey("request-attr-key-1")), equalTo("request-attr-value-1"))
            assertThat(attributes.get(AttributeKey.stringKey("response-attr-key-1")), equalTo("response-attr-value-1"))

            assertThat(attributes.get(AttributeKey.stringKey("request-attr-key-2")), equalTo("request-attr-value-2"))
            assertThat(attributes.get(AttributeKey.stringKey("response-attr-key-2")), equalTo("response-attr-value-2"))
        }
    }

    private fun mcpRequest(
        message: McpTool.Call.Request = McpTool.Call.Request(McpTool.Call.Request.Params(ToolName.of("test")), "1"),
        http: Request = Request(POST, "/mcp")
    ) = McpRequest(message, with(McpJson) { http.json(message) }.with(Header.MCP_PROTOCOL_VERSION of ProtocolVersion.LATEST_VERSION))

    private fun spanModifier(
        requestAttribute: Pair<String, String>,
        responseAttribute: Pair<String, String>,
    ) = object : McpOpenTelemetrySpanModifier {
        override operator fun invoke(sb: Span, request: McpRequest) {
            sb.setAttribute(requestAttribute.first, requestAttribute.second)
        }

        override operator fun invoke(sb: Span, response: McpResponse) {
            sb.setAttribute(responseAttribute.first, responseAttribute.second)
        }
    }
}
