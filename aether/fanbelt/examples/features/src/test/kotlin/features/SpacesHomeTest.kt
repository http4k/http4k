package features

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.core.Method.POST
import org.http4k.core.Request
import org.http4k.core.body.form
import org.http4k.fanbelt.testing.infrastructure.TestRuntime
import org.http4k.fanbelt.testing.infrastructure.TestScheduler
import org.http4k.fanbelt.testing.webdriver.asFanbeltWebDriver
import org.http4k.testing.toHttpHandler
import org.junit.jupiter.api.Test
import org.openqa.selenium.By

class SpacesHomeTest {
    private val scheduler = TestScheduler()
    private val app = App(TestRuntime(scheduler)).apply { start() }
    private val browser = app.handler.toHttpHandler().asFanbeltWebDriver(scheduler)

    private fun spaces() = browser.findElements(By.cssSelector("#spaces a")).map { it.text }

    @Test
    fun `spaces are shown a page at a time, oldest first, with a link to the next page`() {
        (1..21).forEach { app.handler.http!!(Request(POST, "/spaces").form("space", "space-$it")) }
        browser.get("http://localhost/")
        assertThat(spaces().size to spaces().last(), equalTo(20 to "space-20"))

        browser.findElement(By.linkText("More spaces")).click()

        assertThat(spaces(), equalTo(listOf("space-21")))
        assertThat(browser.findElements(By.linkText("More spaces")).size, equalTo(0))
    }
}
