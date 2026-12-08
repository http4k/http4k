package org.http4k.fanbelt.events

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.core.Method.GET
import org.http4k.core.PolyHandler
import org.http4k.core.Request
import org.http4k.core.Status.Companion.INTERNAL_SERVER_ERROR
import org.http4k.core.then
import org.http4k.events.Event
import org.http4k.routing.bind
import org.http4k.routing.poly
import org.junit.jupiter.api.Test

class ReportFailuresTest {
    private val reported = mutableListOf<Event>()
    private val broken = IllegalStateException("broken")
    private val app = ReportFailures { reported += it }.then(
        poly("/things" bind PolyHandler(http = { throw broken }, sse = { throw broken })),
    )

    @Test
    fun `a request that throws is reported, and answered 500`() {
        assertThat(app.http!!(Request(GET, "/things")).status, equalTo(INTERNAL_SERVER_ERROR))

        assertThat(reported, equalTo(listOf<Event>(RequestFailed(broken))))
    }

    @Test
    fun `a stream that throws is reported, and answered 500`() {
        assertThat(app.sse!!(Request(GET, "/things")).status, equalTo(INTERNAL_SERVER_ERROR))

        assertThat(reported, equalTo(listOf<Event>(StreamFailed(broken))))
    }
}
