package org.http4k.filter

import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.sse.Sse
import org.http4k.sse.SseMessage

class OpenStream : Sse {
    private val closed = mutableListOf<() -> Unit>()
    override val connectRequest = Request(GET, "/")
    override fun send(message: SseMessage) = this
    override fun onClose(fn: () -> Unit) = apply { closed += fn }
    override fun close() = closed.forEach { it() }
}
