package org.http4k.fanbelt.page

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.fanbelt.acmeWorkspace
import org.http4k.fanbelt.bus.Topic
import org.http4k.fanbelt.connect
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.state.DerivedState
import org.http4k.fanbelt.testing.infrastructure.TestScheduler
import org.http4k.template.ViewModel
import org.http4k.testing.ApprovalTest
import org.http4k.testing.Approver
import org.http4k.testing.assertApproved
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap

@ExtendWith(ApprovalTest::class)
class FirstConnectTest {
    private data class Shown(val id: String, val value: String) : ViewModel
    private data class Shell(val signals: String) : ViewModel

    private val scheduler = TestScheduler(Instant.parse("2026-01-01T00:00:00Z"))
    private val infra = AppInfra(AppRuntime(scheduler = scheduler)).apply { start() }
    private val topic = Topic.of("t")
    private val values = ConcurrentHashMap(mapOf("a" to "a1", "b" to "b1"))
    private val workspace = acmeWorkspace(infra)

    private fun region(id: String) = Region(id, { """<p id="${(it as Shown).id}">${it.value}</p>""" }, DerivedState<Unit, String>(id) { ctx, _ ->
        ctx.watch(topic)
        values.getValue(id)
    }) { value -> Shown(id, value) }

    private val page = Page(workspace, Layout(listOf(region("a"), region("b")), { (it as Shell).signals }) { shell -> Shell(shell.signals) })

    private fun paintedSignals() = page.http(Request(GET, "/")).bodyString()

    private fun connect(signals: String?): String {
        val stream = page.connect(if (signals == null) Request(GET, "/") else Request(GET, "/").query("datastar", signals))
        scheduler.runUntilIdle()
        return stream.received.joinToString("")
    }

    @Test
    fun `a first connect after the page sends only what changed since it was painted, and clears what the page knew`(approver: Approver) {
        val signals = paintedSignals()
        values["b"] = "b2"

        approver.assertApproved(connect(signals))
    }

    @Test
    fun `a connect without the page's digests, such as a reconnect, gets every region`(approver: Approver) {
        approver.assertApproved(connect(null))
    }

    @Test
    fun `digests that don't parse are ignored`() {
        assertThat(connect("not json"), equalTo(connect(null)))
    }
}
