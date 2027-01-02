/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.filter.stateless

import io.opentelemetry.sdk.testing.exporter.InMemorySpanExporter
import io.opentelemetry.sdk.trace.SdkTracerProvider
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor
import org.http4k.ai.mcp.stateless.protocol.messages.McpJsonRpcMessage
import org.http4k.ai.mcp.stateless.protocol.messages.McpJsonRpcRequest
import org.http4k.ai.mcp.stateless.server.protocol.McpRequest
import org.http4k.ai.mcp.stateless.server.protocol.McpResponse
import org.http4k.core.Method.POST
import org.http4k.core.Request

fun McpJsonRpcRequest.asMcpRequest() = McpRequest(this, Request(POST, "/"))

fun McpJsonRpcMessage.asMcpResponse() = McpResponse.Ok(this)

fun recordingSpan() = SdkTracerProvider.builder()
    .addSpanProcessor(SimpleSpanProcessor.create(InMemorySpanExporter.create()))
    .build().get("test").spanBuilder("test").startSpan()
