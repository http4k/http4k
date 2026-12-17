/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.wiretap.otel

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import io.opentelemetry.api.common.AttributeKey
import io.opentelemetry.api.common.Attributes
import io.opentelemetry.api.logs.Severity
import io.opentelemetry.api.trace.SpanContext
import io.opentelemetry.api.trace.SpanKind
import io.opentelemetry.api.trace.TraceFlags
import io.opentelemetry.api.trace.TraceState
import io.opentelemetry.sdk.testing.logs.TestLogRecordData
import io.opentelemetry.sdk.trace.data.EventData
import io.opentelemetry.sdk.trace.data.StatusData
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Status.Companion.NOT_FOUND
import org.http4k.testing.Approver
import org.http4k.util.FixedClock
import org.http4k.wiretap.HttpWiretapFunctionContract
import org.http4k.wiretap.McpWiretapFunctionContract
import org.http4k.wiretap.domain.LogStore
import org.http4k.wiretap.domain.TraceStore
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.util.DefaultLocale

class GetTraceTest : HttpWiretapFunctionContract, McpWiretapFunctionContract {

    override val toolName = "get_trace"

    private val traceStore = TraceStore.InMemory()
    private val logStore = LogStore.InMemory()

    override val function = GetTrace(traceStore, logStore, FixedClock)

    private fun recordSpan(
        traceId: String,
        spanId: String = "1234567890abcdef",
        name: String = "test",
        parentSpanId: String = "0000000000000000",
        kind: SpanKind = SpanKind.SERVER,
        serviceName: String = "",
        startNanos: Long = 1000000,
        endNanos: Long = 2000000,
        status: StatusData = StatusData.ok(),
        events: List<EventData> = emptyList(),
        attributes: Attributes = Attributes.empty()
    ) {
        traceStore.record(testSpanData(traceId, spanId, name, parentSpanId, kind, serviceName, startNanos, endNanos, status, events, attributes))
    }

    @Test
    fun `http returns trace detail`(approver: Approver) {
        recordSpan("00000000000000000000000000000001")
        approver.assertApproved(httpClient()(Request(GET, "/00000000000000000000000000000001")))
    }

    @Test
    fun `http returns 404 for unknown trace`() {
        val response = httpClient()(Request(GET, "/00000000000000000000000000000099"))
        assertThat(response.status, equalTo(NOT_FOUND))
    }

    @Test
    fun `mcp returns trace detail`(approver: Approver) {
        recordSpan("00000000000000000000000000000001")
        approver.assertToolResponse(mapOf("trace_id" to "00000000000000000000000000000001"))
    }

    @Test
    fun `mcp returns error for unknown trace`(approver: Approver) {
        approver.assertToolResponse(mapOf("trace_id" to "00000000000000000000000000000099"))
    }

    private fun recordLog(
        traceId: String,
        spanId: String = "1234567890abcdef",
        body: String = "TestEvent",
        severity: Severity = Severity.INFO
    ) {
        logStore.record(
            TestLogRecordData.builder()
                .setSpanContext(SpanContext.create(traceId, spanId, TraceFlags.getSampled(), TraceState.getDefault()))
                .setBody(body)
                .setSeverity(severity)
                .setTimestamp(1000000, java.util.concurrent.TimeUnit.NANOSECONDS)
                .setAttributes(Attributes.of(AttributeKey.stringKey("key"), "value"))
                .build()
        )
    }

    @Test
    fun `http returns trace detail with logs`(approver: Approver) {
        recordSpan("00000000000000000000000000000001")
        recordLog("00000000000000000000000000000001", spanId = "1234567890abcdef", body = "something happened")
        approver.assertApproved(httpClient()(Request(GET, "/00000000000000000000000000000001")))
    }

    @Test
    fun `http returns trace detail with events and array attributes`(approver: Approver) {
        recordSpan(
            "00000000000000000000000000000001",
            attributes = Attributes.of(AttributeKey.longArrayKey("http.codes"), listOf(200L, 301L, 404L)),
            events = listOf(
                EventData.create(
                    1500000, "validation-start",
                    Attributes.of(AttributeKey.stringKey("field"), "email")
                ),
                EventData.create(
                    1800000, "validation-end",
                    Attributes.empty()
                )
            )
        )
        approver.assertApproved(httpClient()(Request(GET, "/00000000000000000000000000000001")))
    }

    @Test
    @DefaultLocale(language = "en")
    fun `http returns multi-service trace with internal spans`(approver: Approver) {
        val traceId = "00000000000000000000000000000002"
        recordSpan(traceId, spanId = "aaaaaaaaaaaaaaaa", name = "GET /", kind = SpanKind.SERVER, serviceName = "frontend", startNanos = 1000000, endNanos = 5000000)
        recordSpan(traceId, spanId = "bbbbbbbbbbbbbbbb", parentSpanId = "aaaaaaaaaaaaaaaa", name = "handle order", kind = SpanKind.INTERNAL, serviceName = "frontend", startNanos = 1250000, endNanos = 4750000)
        recordSpan(traceId, spanId = "cccccccccccccccc", parentSpanId = "bbbbbbbbbbbbbbbb", name = "GET /api", kind = SpanKind.CLIENT, serviceName = "frontend", startNanos = 1500000, endNanos = 4500000)
        recordSpan(traceId, spanId = "dddddddddddddddd", parentSpanId = "cccccccccccccccc", name = "GET /api", kind = SpanKind.SERVER, serviceName = "backend", startNanos = 2000000, endNanos = 4000000)
        approver.assertApproved(httpClient()(Request(GET, "/$traceId")))
    }
}
