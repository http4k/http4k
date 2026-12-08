package org.http4k.fanbelt.testing.infrastructure

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.core.HttpHandler
import org.http4k.core.Method.POST
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.OK
import org.http4k.core.then
import org.junit.jupiter.api.Test

class WaitForBackgroundWorkTest {
    private val scheduler = TestScheduler()
    private val done = mutableListOf<String>()
    private val app: HttpHandler = { request ->
        scheduler.execute { done += request.uri.path }
        Response(OK)
    }

    @Test
    fun `the work a request starts has run by the time its response comes back`() {
        WaitForBackgroundWork(scheduler).then(app)(Request(POST, "/reserve"))

        assertThat(done, equalTo(listOf("/reserve")))
    }
}
