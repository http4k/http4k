/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.filter.stateless

import io.opentelemetry.api.common.Attributes
import io.opentelemetry.api.metrics.Meter
import org.http4k.ai.mcp.stateless.server.protocol.McpFilter
import org.http4k.metrics.Http4kOpenTelemetry
import java.time.Clock
import java.time.Clock.systemUTC
import java.time.Duration

/**
 * OpenTelemetry metrics for MCP servers: records `mcp.server.operation.duration` as the GenAI MCP conventions define it.
 */
fun McpFilters.OpenTelemetryMetrics(
    meter: Meter = Http4kOpenTelemetry.meter,
    clock: Clock = systemUTC()
): McpFilter {
    val duration = meter.histogramBuilder("mcp.server.operation.duration")
        .setDescription("MCP request or notification duration as observed on the receiver")
        .setUnit("s")
        .setExplicitBucketBoundariesAdvice(BUCKET_BOUNDARIES)
        .build()

    return McpFilter { next ->
        { req ->
            val start = clock.instant()

            fun record(outcome: Attributes) = duration.record(
                Duration.between(start, clock.instant()).toNanos() / 1e9,
                Attributes.builder()
                    .putAll(req.operationAttributes())
                    .putAll(req.message.targetAttributes())
                    .putAll(outcome)
                    .build()
            )

            runCatching { next(req) }
                .onSuccess { record(it.errorAttributes()) }
                .onFailure { record(Attributes.of(ERROR_TYPE, it.javaClass.name)) }
                .getOrThrow()
        }
    }
}

private val BUCKET_BOUNDARIES = listOf(0.01, 0.025, 0.05, 0.1, 0.25, 0.5, 1.0, 2.5, 5.0, 10.0, 30.0, 60.0, 120.0, 300.0)
