package org.http4k.fanbelt.bus

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import com.natpryce.hamkrest.greaterThan
import com.natpryce.hamkrest.hasElement
import com.natpryce.hamkrest.isEmpty
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.fanbelt.testing.eventually
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

abstract class TransportContract {
    abstract fun transport(): Transport

    abstract fun dropConnections()

    private val runtime = AppRuntime().withEvents {}
    private val opened = CopyOnWriteArrayList<Transport>()
    private val topic = TenantId.of("t-${System.nanoTime()}")(Topic.of("t"))
    private val heard = CopyOnWriteArrayList<Topic>()
    private val reconnects = AtomicInteger()

    private fun started(received: (Topic) -> Unit = {}, reconnected: () -> Unit = {}) = transport().apply {
        start(runtime, received, reconnected)
        opened += this
    }

    private fun listener() = started({ heard += it }, { reconnects.incrementAndGet() }).apply { interested(Interest.of(topic)) }

    private fun Transport.reaches() {
        val sent = Topic.of("${topic.value}/${UUID.randomUUID()}")
        eventually {
            send(setOf(sent))
            assertThat(heard, hasElement(sent))
        }
    }

    @AfterEach
    fun close() {
        opened.forEach(Transport::close)
        runtime.close()
    }

    @Test
    fun `a message reaches another node interested in it`() {
        listener()

        started().reaches()
    }

    @Test
    fun `topics sent together all arrive`() {
        listener()
        val sender = started()
        sender.reaches()
        val together = (1..5).map { Topic.of("${topic.value}/together-$it") }.toSet()

        sender.send(together)

        eventually { assertThat(together - heard.toSet(), isEmpty) }
    }

    @Test
    fun `a node doesn't hear its own message, though another node does`() {
        val own = CopyOnWriteArrayList<Topic>()
        val sender = started({ own += it }).apply { interested(Interest.of(topic)) }
        listener()

        sender.reaches()
        sender.reaches()

        assertThat(own, equalTo(emptyList()))
    }

    @Test
    fun `a node that loses its connection says it has reconnected, and hears again`() {
        listener()
        val sender = started()
        sender.reaches()
        val before = reconnects.get()

        dropConnections()

        eventually { assertThat(reconnects.get(), greaterThan(before)) }
        sender.reaches()
    }
}
