package org.http4k.fanbelt.testing.example

import com.microsoft.playwright.Page
import com.microsoft.playwright.Playwright
import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.tenancy.PlainTenancy
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.fanbelt.tenancy.invoke
import org.http4k.fanbelt.testing.Verdict
import org.http4k.fanbelt.testing.infrastructure.TestScheduler
import org.http4k.fanbelt.testing.playwright.navigates
import org.http4k.fanbelt.testing.playwright.newPage
import org.http4k.fanbelt.testing.playwright.verdictAt
import org.http4k.playwright.Http4kBrowser
import org.http4k.server.Jetty
import org.http4k.server.uri
import org.http4k.util.PortBasedTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import java.time.Instant

class PlaywrightGreetingDriver : GreetingDriver, AutoCloseable {
    private val scheduler = TestScheduler(Instant.now())
    private val pump = scheduler.pumping()
    private val runtime = AppRuntime(clock = scheduler.clock, scheduler = scheduler)
    private val infra = AppInfra(runtime)
    private val server = GreetingApp(runtime) { infra }.asServer(Jetty(0)).start()

    init {
        PlainTenancy.create(infra, TenantId.of("acme"))
    }

    private val playwright = Playwright.create()
    private val browser = Http4kBrowser(playwright.chromium().launch(), server.uri())

    override fun visitor(name: String) = PlaywrightVisitor(PersonName.of(name))

    inner class PlaywrightVisitor(private val me: PersonName) : Visitor {
        private var tab: Page? = null
        private val page get() = tab ?: browser.newPage(personCookie(me)).apply { navigate("/acme/") }.also { tab = it }

        override fun watches() {
            page
        }

        override fun says(text: String) = page.verdictAt(".error") {
            page.locator("input.text").fill(text)
            page.locator("input.text").press("Enter")
        }

        override fun clears(): Verdict {
            val button = page.locator("button.clear")
            if (button.count() == 0) return Verdict.Unavailable
            return page.verdictAt(".error") { button.click() }
        }

        override fun sees(): String? = page.locator("#greeting .text").takeIf { it.count() > 0 }?.innerText()

        override fun leaves() {
            tab?.context()?.close()
            tab = null
            scheduler.noticeClosedTabs()
        }

        override fun watchers() = page.locator("#watching span").allInnerTexts().toSet()

        fun shares() = page.navigates(".error", "/acme/shared") { page.locator("button.share").click() }

        fun shared() = page.locator("p.shared").innerText()
    }

    override fun close() {
        pump.close()
        playwright.close()
        server.stop()
    }
}

class GreetingPlaywrightTest : GreetingContract, PortBasedTest {
    override val driver = PlaywrightGreetingDriver()

    @AfterEach
    fun close() = driver.close()

    @Test
    fun `sharing goes to a page that shows the greeting, and with nothing to share it's refused where you are`() {
        val ann = driver.visitor("ann")

        assertThat(ann.shares(), equalTo(Verdict.Rejected("Nothing to share")))

        ann.says("hello")
        assertThat(ann.shares(), equalTo(Verdict.Accepted))
        assertThat(ann.shared(), equalTo("hello"))
    }
}
