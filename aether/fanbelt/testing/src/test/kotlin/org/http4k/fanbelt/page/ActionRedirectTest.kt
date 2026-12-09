package org.http4k.fanbelt.page

import com.microsoft.playwright.Page
import com.microsoft.playwright.Playwright
import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.endsWith
import org.http4k.core.Filter
import org.http4k.core.HttpHandler
import org.http4k.core.Method.GET
import org.http4k.core.Method.POST
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.OK
import org.http4k.core.Uri
import org.http4k.core.then
import org.http4k.fanbelt.feature.Allowed
import org.http4k.fanbelt.feature.Changes
import org.http4k.fanbelt.feature.Feature
import org.http4k.fanbelt.feature.Hidden
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.Node
import org.http4k.fanbelt.input.GoTo
import org.http4k.fanbelt.state.topic
import org.http4k.fanbelt.tenancy.PlainTenancy
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.fanbelt.tenancy.Workspace
import org.http4k.fanbelt.tenancy.execute
import org.http4k.fanbelt.tenancy.invoke
import org.http4k.fanbelt.testing.infrastructure.TestRuntime
import org.http4k.fanbelt.testing.infrastructure.TestScheduler
import org.http4k.lens.html
import org.http4k.playwright.Http4kBrowser
import org.http4k.routing.bind
import org.http4k.routing.poly
import org.http4k.routing.routes
import org.http4k.server.Jetty
import org.http4k.server.uri
import org.http4k.template.ViewModel
import org.http4k.util.PortBasedTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit.SECONDS

class ActionRedirectTest : PortBasedTest {
    private class Membership {
        @Volatile
        var inside = true
    }

    private class Club(membership: Membership) : Feature<Membership, String>({ membership }) {
        val inside by state { it.inside }
        val member by rule { ctx, _ -> if (ctx.read(inside)) Allowed(Unit) else Hidden }
        val leave by operation { club, _, _: Unit ->
            club.inside = false
            Changes.of(inside.topic())
        }
    }

    private data class Shown(val html: String) : ViewModel

    private val scheduler = TestScheduler(Instant.now())
    private var pump = scheduler.pumping()
    private val club = Club(Membership())
    private val sam = { _: Request -> "sam" }
    private val acme = TenantId.of("acme")
    private val infra = AppInfra(TestRuntime(scheduler))
    private val workspace = Workspace(infra, "/", { acme }, { Uri.of("/") })

    private val acted = CountDownLatch(1)
    private val elsewhereAsked = CountDownLatch(1)
    private val goneAsked = CountDownLatch(1)

    private val room = Page(
        workspace,
        Layout<String>(emptyList(), { (it as Shown).html }) { shell -> Shown(roomHtml(shell)) },
        Viewing(sam, club.member, { Uri.of("/gone") }),
    )

    private lateinit var server: AutoCloseable
    private lateinit var playwright: Playwright

    @AfterEach
    fun stop() {
        pump.close()
        playwright.close()
        server.close()
    }

    @Test
    fun `an action's redirect isn't overridden when its page then loses the viewer`() {
        val page = open(
            leave = workspace.execute(club.leave, sam, feedback = GoTo { Uri.of("/elsewhere") }) { _: Request -> },
            elsewhere = { elsewhereAsked.countDown(); goneAsked.await(2, SECONDS); landed("elsewhere") },
            gone = { goneAsked.countDown(); landed("gone") },
        )

        page.locator("#leave").click()
        elsewhereAsked.await(5, SECONDS)
        pump = scheduler.pumping()

        assertThat(landingOf(page), endsWith("/elsewhere"))
    }

    @Test
    fun `an action's redirect overrides its page's redirect for lost access that came first`() {
        val untilTheStreamHasLeft = Filter { next -> { request -> next(request).also { acted.countDown(); goneAsked.await(2, SECONDS) } } }
        val page = open(
            leave = untilTheStreamHasLeft.then(workspace.execute(club.leave, sam, feedback = GoTo { Uri.of("/elsewhere") }) { _: Request -> }),
            elsewhere = { elsewhereAsked.countDown(); landed("elsewhere") },
            gone = { goneAsked.countDown(); elsewhereAsked.await(2, SECONDS); landed("gone") },
        )

        page.locator("#leave").click()
        acted.await(5, SECONDS)
        pump = scheduler.pumping()

        assertThat(landingOf(page), endsWith("/elsewhere"))
    }

    private fun open(leave: HttpHandler, elsewhere: HttpHandler, gone: HttpHandler): Page {
        val app = poly(
            listOf(routes("/leave" bind POST to leave, "/elsewhere" bind GET to elsewhere, "/gone" bind GET to gone)),
            "/room" bind room,
        )
        val started = Node(app, infra).asServer(Jetty(0)).start()
        server = started
        PlainTenancy.create(infra, acme)
        playwright = Playwright.create()
        val page = Http4kBrowser(playwright.chromium().launch(), started.uri()).newPage()
        page.waitForResponse({ it.request().method() == GET.name && "/room?" in it.url() }) { page.navigate("/room") }
        pump.close()
        return page
    }

    private fun landingOf(page: Page): String {
        page.waitForURL({ it.endsWith("/elsewhere") || it.endsWith("/gone") })
        return page.url()
    }

    private fun landed(where: String) = Response(OK).html("<!doctype html><title>$where</title><p>$where</p>")

    private fun roomHtml(shell: PageShell) = """<!doctype html>
        <html>
        <head><script type="module" src="https://cdn.jsdelivr.net/gh/starfederation/datastar@v1.0.4/bundles/datastar.js"></script></head>
        <body data-init="${shell.connect}"><button id="leave" data-on:click="@post('/leave')">Leave</button></body>
        </html>"""
}
