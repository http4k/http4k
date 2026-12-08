package org.http4k.fanbelt.testing.infrastructure

import org.http4k.config.Environment
import org.http4k.fanbelt.bus.memory.InMemoryBroker
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.infrastructure.Node
import org.http4k.fanbelt.presence.memory.InMemoryPresenceBackend
import org.http4k.fanbelt.store.DocumentStorage
import org.http4k.fanbelt.store.memory.InMemoryDocumentStorage
import java.time.Duration

/**
 * Several in-process nodes sharing storage, presence and a broker, for tests.
 */
class InMemoryCluster(val runtime: TestRuntime = TestRuntime(), storage: (AppRuntime) -> DocumentStorage = { InMemoryDocumentStorage() }) {
    val storage = storage(runtime)
    private val presenceBackend = InMemoryPresenceBackend()
    private val broker = InMemoryBroker()

    fun node(): (AppRuntime) -> AppInfra = { runtime -> AppInfra(runtime, broker.transport(), presenceBackend, Environment.EMPTY) { storage } }

    fun tick(by: Duration) {
        runtime.scheduler.tick(by)
        runtime.scheduler.runUntilIdle()
    }
}

fun Node.dies() = close()
