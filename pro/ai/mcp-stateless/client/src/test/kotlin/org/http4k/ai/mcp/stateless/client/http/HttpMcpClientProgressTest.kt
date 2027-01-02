/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.client.http

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import dev.forkhandles.result4k.valueOrNull
import org.http4k.ai.mcp.stateless.ToolResponse
import org.http4k.ai.mcp.stateless.model.Content.Text
import org.http4k.ai.mcp.stateless.model.LogLevel.info
import org.http4k.ai.mcp.stateless.model.LogMessage
import org.http4k.ai.mcp.stateless.model.McpEntity
import org.http4k.ai.mcp.stateless.model.Progress
import org.http4k.ai.mcp.stateless.model.Tool
import org.http4k.ai.mcp.stateless.protocol.ServerMetaData
import org.http4k.ai.mcp.stateless.protocol.Version
import org.http4k.ai.mcp.stateless.server.capability.tools
import org.http4k.ai.mcp.stateless.server.http.HttpMcp
import org.http4k.ai.mcp.stateless.server.protocol.McpProtocol
import org.http4k.ai.mcp.stateless.server.security.NoMcpSecurity
import org.http4k.ai.model.ToolName
import org.http4k.core.Uri
import org.http4k.routing.stateless.bind
import org.http4k.server.Helidon
import org.http4k.server.asServer
import org.http4k.util.PortBasedTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test

class HttpMcpClientProgressTest : PortBasedTest {

    private val tools = tools(
        Tool("greet", "greets") bind { req ->
            req.client.progress("t", 1, 2.0, "step1")
            req.client.progress("t", 2, 2.0, "step2")
            req.client.log("hello", info)
            ToolResponse.Ok("done")
        }
    )
    private val server = HttpMcp(
        McpProtocol(
            ServerMetaData(McpEntity.of("streamer"), Version.of("1.0.0")),
            tools = tools
        ), NoMcpSecurity
    )
        .asServer(Helidon(0)).start()

    private fun client() = HttpMcpClient(Uri.of("http://localhost:${server.port()}/mcp"))

    @AfterEach
    fun stopServer() {
        server.stop()
    }

    @Test
    fun `progress and log stream to the per-call callbacks, then the result returns`() {
        val client = client()
        val progresses = mutableListOf<Progress>()
        val logs = mutableListOf<LogMessage>()
        try {
            val result = client.tools().call(
                ToolName.of("greet"),
                onProgress = { progresses += it },
                onLog = { logs += it }
            )

            assertThat((result.valueOrNull() as ToolResponse.Ok).content, equalTo(listOf(Text("done"))))
            assertThat(progresses.map { it.progress }, equalTo(listOf(1, 2)))
            assertThat(progresses.last().total, equalTo(2.0))
            assertThat(logs.map { it.level }, equalTo(listOf(info)))
        } finally {
            client.close()
        }
    }

    @Test
    fun `without callbacks the call is a plain single-JSON response`() {
        val client = client()
        client.use { client ->
            assertThat(
                (client.tools().call(ToolName.of("greet")).valueOrNull() as ToolResponse.Ok).content,
                equalTo(listOf(Text("done")))
            )
        }
    }
}
