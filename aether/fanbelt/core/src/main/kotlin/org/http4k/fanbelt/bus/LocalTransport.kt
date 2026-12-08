package org.http4k.fanbelt.bus

import org.http4k.fanbelt.infrastructure.AppRuntime

internal object LocalTransport : Transport {
    override fun send(topics: Set<Topic>) {}

    override fun start(runtime: AppRuntime, received: (Topic) -> Unit, reconnected: () -> Unit) {}

    override fun close() {}
}
