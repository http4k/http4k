/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.server.http

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.ai.mcp.protocol.SessionId
import org.http4k.ai.mcp.protocol.messages.McpPing
import org.http4k.ai.mcp.server.protocol.ClientRequestContext.ClientCall
import org.http4k.ai.mcp.server.protocol.ClientRequestContext.Subscription
import org.http4k.ai.mcp.server.protocol.Session
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.sse.Sse
import org.http4k.sse.SseMessage
import org.junit.jupiter.api.Test

class HttpSessionsTest {
    private val sessions = HttpSessions()
    private val session = Session(SessionId.of("session"))
    private val connect = Request(GET, "/mcp")

    @Test
    fun `a client that subscribes as soon as it receives a response gets that response replayed`() {
        val subscription = ClientSse(connect)
        val call = ClientSse(connect) { sessions.assign(Subscription(session), subscription, connect) }
        sessions.assign(ClientCall(session, 1), call, connect)

        sessions.send(ClientCall(session, 1), McpPing.Request(id = 1))

        assertThat(call.received.size, equalTo(1))
        assertThat(subscription.received, equalTo(call.received))
    }
}

/**
 * The client's end of an SSE connection, which records what it receives and can react to each message.
 */
private class ClientSse(override val connectRequest: Request, private val onReceive: (SseMessage) -> Unit = {}) : Sse {
    val received = mutableListOf<SseMessage>()

    override fun send(message: SseMessage) = apply {
        received += message
        onReceive(message)
    }

    override fun close() {}

    override fun onClose(fn: () -> Unit) = this
}
