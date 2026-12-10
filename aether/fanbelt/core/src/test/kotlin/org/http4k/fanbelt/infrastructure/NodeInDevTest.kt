package org.http4k.fanbelt.infrastructure

import com.natpryce.hamkrest.absent
import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.config.Environment
import org.http4k.core.ContentType.Companion.APPLICATION_JSON
import org.http4k.core.ContentType.Companion.TEXT_HTML
import org.http4k.core.Method.GET
import org.http4k.core.PolyHandler
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.OK
import org.http4k.fanbelt.testing.infrastructure.TestRuntime
import org.http4k.lens.contentType
import org.http4k.sse.SseMessage.Data
import org.http4k.sse.SseResponse
import org.http4k.testing.ApprovalTest
import org.http4k.testing.Approver
import org.http4k.testing.assertApproved
import org.http4k.testing.testSseClient
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(ApprovalTest::class)
class NodeInDevTest {
    private val dev = Environment.from("FANBELT_DEV" to "true")

    private fun inDev(app: PolyHandler) = Node(app, AppInfra(TestRuntime(), env = dev))

    private fun Node.get() = handler.http!!(Request(GET, "/"))

    private val page = PolyHandler({ Response(OK).contentType(TEXT_HTML).header("content-length", "${PAGE.length}").body(PAGE) })

    @Test
    fun `in dev, a page gets the debug panel before its body ends`(approver: Approver) {
        val response = inDev(page).get()

        assertThat(response.header("content-length"), absent())
        approver.assertApproved(response.bodyString(), TEXT_HTML)
    }

    @Test
    fun `in prod, a page is sent as it is`() {
        assertThat(Node(page, AppInfra(TestRuntime())).get().bodyString(), equalTo(PAGE))
    }

    @Test
    fun `in dev, a response that isn't a page is sent as it is`() {
        assertThat(inDev(PolyHandler({ Response(OK).contentType(APPLICATION_JSON).body(JSON) })).get().bodyString(), equalTo(JSON))
    }

    @Test
    fun `in dev, a stream is sent as it is`() {
        val node = inDev(PolyHandler(sse = { SseResponse(OK) { it.send(Data(PAGE)).close() } }))

        assertThat(node.handler.sse!!.testSseClient(Request(GET, "/")).received().toList(), equalTo(listOf(Data(PAGE))))
    }
}

private const val PAGE = "<html><body><p>a page</p></body></html>"
private const val JSON = """{"html":"<body></body>"}"""
