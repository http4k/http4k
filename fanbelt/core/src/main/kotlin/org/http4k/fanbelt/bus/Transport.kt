package org.http4k.fanbelt.bus

import org.http4k.fanbelt.infrastructure.AppRuntime

/**
 * Carries topics between nodes.
 */
interface Transport : AutoCloseable {
    fun send(topics: Set<Topic>)

    fun start(runtime: AppRuntime, received: (Topic) -> Unit, reconnected: () -> Unit)

    fun interested(interest: Interest) {}

    fun uninterested(interest: Interest) {}
}
