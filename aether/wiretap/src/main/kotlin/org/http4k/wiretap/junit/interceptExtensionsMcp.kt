/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.wiretap.junit

import org.http4k.ai.mcp.protocol.McpExtension
import org.http4k.ai.mcp.protocol.ServerMetaData
import org.http4k.ai.mcp.protocol.withExtensions
import org.http4k.ai.mcp.server.capability.ServerCapability
import org.http4k.ai.mcp.server.security.NoMcpSecurity
import org.http4k.core.Filter
import org.http4k.core.NoOp
import org.http4k.core.PolyHandler
import org.http4k.core.Uri
import org.http4k.core.then
import org.http4k.filter.CallToolDetailSpanModifiers
import org.http4k.filter.CompletionDetailSpanModifiers
import org.http4k.filter.GetPromptDetailSpanModifiers
import org.http4k.filter.McpFilters
import org.http4k.filter.OpenTelemetryTracing
import org.http4k.filter.PolyFilters
import org.http4k.filter.ReadResourceDetailSpanModifiers
import org.http4k.filter.defaultMcpOtelSpanModifiers
import org.http4k.routing.mcp
import org.http4k.wiretap.Context
import org.http4k.wiretap.domain.LogStore
import org.http4k.wiretap.domain.TraceStore
import org.http4k.wiretap.domain.TransactionStore
import org.http4k.wiretap.junit.RenderMode.OnFailure
import org.http4k.wiretap.livingdoc.LivingDocRenderer.Companion.defaultLivingDocSections
import org.http4k.wiretap.livingdoc.LivingDocSection
import org.http4k.wiretap.otel.breakdown.TabContentRenderer
import org.http4k.wiretap.otel.breakdown.defaultTraceReportTabs
import java.io.File
import java.security.SecureRandom
import java.time.Clock
import java.util.Random

/**
 * Intercept an http4k MCP ServerCapability. For whole MCP servers, use poly()
 */
fun Intercept.Companion.mcpCapabilities(
    renderMode: RenderMode = OnFailure,
    redirectFilter: Filter = Filter.NoOp,
    clock: Clock = Clock.systemUTC(),
    random: Random = SecureRandom(byteArrayOf()),
    serverName: String = "http4k-server",
    baseUrl: Uri = Uri.of(""),
    traceStore: TraceStore = TraceStore.InMemory(),
    logStore: LogStore = LogStore.InMemory(),
    transactionStore: TransactionStore = TransactionStore.InMemory(),
    livingDocsSections: List<LivingDocSection> = defaultLivingDocSections,
    traceReportTabs: List<TabContentRenderer> = defaultTraceReportTabs,
    reportDir: File = outputDir,
    vararg extensions: McpExtension,
    capabilityFn: Context.() -> Iterable<ServerCapability>
) = Intercept.poly(
    renderMode,
    redirectFilter,
    clock,
    random,
    serverName,
    baseUrl,
    traceStore,
    logStore,
    transactionStore,
    livingDocsSections,
    traceReportTabs,
    reportDir,
    appFn = {
        PolyFilters.OpenTelemetryTracing(otel())
            .then(
                mcp(
                    ServerMetaData(serverName, "0.0.0").withExtensions(*extensions),
                    NoMcpSecurity,
                    capabilities = capabilityFn().toList().toTypedArray(),
                    mcpFilter = McpFilters.OpenTelemetryTracing(otel(), allModifiers)
                )
            )
    })

private val allModifiers =
    defaultMcpOtelSpanModifiers + CallToolDetailSpanModifiers + CompletionDetailSpanModifiers + GetPromptDetailSpanModifiers + ReadResourceDetailSpanModifiers

/**
 * Intercept an MCP Server. Synonym for poly().
 */
fun Intercept.Companion.mcp(
    renderMode: RenderMode = OnFailure,
    redirectFilter: Filter = Filter.NoOp,
    clock: Clock = Clock.systemUTC(),
    random: Random = SecureRandom(byteArrayOf()),
    serverName: String = "http4k-server",
    baseUrl: Uri = Uri.of(""),
    traceStore: TraceStore = TraceStore.InMemory(),
    logStore: LogStore = LogStore.InMemory(),
    transactionStore: TransactionStore = TransactionStore.InMemory(),
    livingDocsSections: List<LivingDocSection> = defaultLivingDocSections,
    traceReportTabs: List<TabContentRenderer> = defaultTraceReportTabs,
    reportDir: File = outputDir,
    appFn: Context.() -> PolyHandler
) = poly(
    renderMode, redirectFilter, clock, random, serverName, baseUrl,
    traceStore, logStore, transactionStore, livingDocsSections, traceReportTabs, reportDir, appFn
)
