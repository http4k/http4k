package org.http4k.fanbelt.testing.example

import org.http4k.core.then
import org.http4k.events.Events
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.tenancy.PlainTenancy
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.fanbelt.tenancy.invoke
import org.http4k.fanbelt.testing.Verdict
import org.http4k.fanbelt.testing.infrastructure.TestRuntime
import org.http4k.fanbelt.testing.infrastructure.TestScheduler
import org.http4k.fanbelt.testing.webdriver.asFanbeltWebDriver
import org.http4k.fanbelt.testing.webdriver.verdictAt
import org.http4k.filter.ClientFilters
import org.http4k.testing.RecordingEvents
import org.http4k.testing.toHttpHandler
import org.openqa.selenium.By

class UiGreetingDriver(events: Events = RecordingEvents()) : GreetingDriver {
    private val scheduler = TestScheduler()
    private val runtime = TestRuntime(scheduler).withEvents(events)
    private val infra = AppInfra(runtime)
    private val node = GreetingApp(runtime) { infra }.apply { start() }

    init {
        PlainTenancy.create(infra, TenantId.of("acme"))
    }

    override fun visitor(name: String): Visitor = object : Visitor {
        private val cookie = personCookie(PersonName.of(name))
        private val browser = ClientFilters.SetCookie(cookie).then(node.handler.toHttpHandler()).asFanbeltWebDriver(scheduler)
        private var visited = false

        override fun watches() = visit()

        override fun says(text: String): Verdict {
            visit()
            browser.findElement(By.cssSelector("input.text")).run {
                clear()
                sendKeys(text)
                submit()
            }
            return browser.verdictAt(By.cssSelector(".error"))
        }

        override fun clears(): Verdict {
            visit()
            val button = browser.findElements(By.cssSelector("button.clear")).firstOrNull()
                ?: return Verdict.Unavailable
            button.click()
            return browser.verdictAt(By.cssSelector(".error"))
        }

        override fun leaves() {
            browser.close()
            scheduler.runUntilIdle()
            visited = false
        }

        override fun watchers(): Set<String> {
            visit()
            return browser.findElements(By.cssSelector("#watching span")).map { it.text }.toSet()
        }

        override fun sees(): String? {
            visit()
            return browser.findElements(By.cssSelector("#greeting .text")).firstOrNull()?.text
        }

        private fun visit() {
            if (visited) return
            browser.get("http://localhost/acme/")
            visited = true
        }
    }
}

class GreetingUiTest : GreetingContract {
    override val driver = UiGreetingDriver()
}
