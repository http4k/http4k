/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.server.protocol

import org.http4k.core.Request
import org.http4k.sse.PushAdaptingSse
import org.http4k.sse.SseMessage
import java.io.IOException
import java.io.OutputStream
import java.util.concurrent.atomic.AtomicBoolean

internal class PipedSse(
    private val output: OutputStream,
    connectRequest: Request,
    private val onFirstSend: () -> Unit = {},
) : PushAdaptingSse(connectRequest) {
    private val firstSend = AtomicBoolean(true)

    override fun send(message: SseMessage) = apply {
        if (firstSend.compareAndSet(true, false)) onFirstSend()
        try {
            output.write(message.toMessage().toByteArray())
            output.flush()
        } catch (_: IOException) {
            close()
        }
    }

    override fun close() {
        triggerClose()
        runCatching { output.close() }
    }
}
