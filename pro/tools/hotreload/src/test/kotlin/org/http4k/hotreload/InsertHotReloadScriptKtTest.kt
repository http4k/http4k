/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.hotreload

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.endsWith
import com.natpryce.hamkrest.equalTo
import org.http4k.client.JavaHttpClient
import org.http4k.core.ContentType.Companion.TEXT_HTML
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status
import org.http4k.core.then
import org.http4k.hamkrest.hasBody
import org.http4k.lens.contentType
import org.http4k.server.Helidon
import org.http4k.server.asServer
import org.http4k.testing.Approver
import org.http4k.testing.HtmlApprovalTest
import org.http4k.util.PortBasedTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(HtmlApprovalTest::class)
class InsertHotReloadScriptKtTest : PortBasedTest {

    @Test
    fun `inserts script into HTML`(approver: Approver) {
        val app = InsertHotReloadScript("/foo").then { req: Request ->
            Response(Status.OK).contentType(TEXT_HTML)
                .body("<html><head></head><body></body></html>")
        }

        approver.assertApproved(app(Request(GET, "/foo")))
    }

    @Test
    fun `ignores non HTML`(approver: Approver) {
        val app = InsertHotReloadScript("/foo").then { req: Request -> Response(Status.OK).body("foo") }
        assertThat(app(Request(GET, "")), hasBody("foo"))
    }

    @Test
    fun `inserts the script once, before the last end of the body`() {
        val page = "<html><body><script>const end = '</body>'</script></body></html>"
        val app = InsertHotReloadScript("/foo").then { _: Request -> Response(Status.OK).contentType(TEXT_HTML).body(page) }

        val body = app(Request(GET, "/")).bodyString()

        assertThat(Regex("location.reload").findAll(body).count(), equalTo(1))
        assertThat(body.substringAfterLast("</script>"), equalTo("</body></html>"))
    }

    @Test
    fun `appends the script to a page without an end to its body`() {
        val app = InsertHotReloadScript("/foo").then { _: Request -> Response(Status.OK).contentType(TEXT_HTML).body("<p>a page</p>") }

        assertThat(app(Request(GET, "/")).bodyString(), endsWith("</script>"))
    }

    @Test
    fun `a page with non-ASCII text arrives whole`() {
        val page = "<html><body><p>café — ☕</p></body></html>"
        val app = InsertHotReloadScript("/foo").then { _: Request ->
            Response(Status.OK).contentType(TEXT_HTML).header("content-length", "${page.toByteArray().size}").body(page)
        }

        app.asServer(Helidon(0)).start().use { server ->
            val body = JavaHttpClient()(Request(GET, "http://localhost:${server.port()}/")).bodyString()

            assertThat(body, endsWith("</body></html>"))
        }
    }
}
