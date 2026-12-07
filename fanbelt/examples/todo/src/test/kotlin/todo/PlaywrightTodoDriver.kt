package todo

import com.microsoft.playwright.Locator
import com.microsoft.playwright.Page
import com.microsoft.playwright.Playwright
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.store.DocumentStorage
import org.http4k.fanbelt.store.memory.InMemoryDocumentStorage
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.fanbelt.tenancy.create
import org.http4k.fanbelt.testing.playwright.posting
import org.http4k.fanbelt.testing.playwright.verdictAt
import org.http4k.playwright.Http4kBrowser
import org.http4k.server.Jetty
import org.http4k.server.uri
import org.http4k.util.PortBasedTest
import org.junit.jupiter.api.AfterEach
import todo.domain.TodoList
import todo.domain.TodoTitle
import java.time.Instant.ofEpochMilli

class PlaywrightTodoDriver(private val storage: DocumentStorage = InMemoryDocumentStorage()) : TodoDriver, AutoCloseable {
    private val runtime = AppRuntime()
    private val infra = AppInfra(runtime) { storage }
    private val app = App(runtime) { infra }
    private val server = app.asServer(Jetty(0)).start()
    private val playwright = Playwright.create()
    private val browser = Http4kBrowser(playwright.chromium().launch(), server.uri())

    init {
        TodoLists(infra).create(TodoList(TenantId.of("acme"), ofEpochMilli(0)))
    }

    override fun user(name: String): User = PlaywrightUser()

    override fun close() {
        playwright.close()
        server.stop()
    }

    private inner class PlaywrightUser : User {
        private val page: Page by lazy { browser.newPage().apply { navigate("/lists/acme/") } }

        override fun watches() {
            page
        }

        override fun adds(title: String) = page.verdictAt(".error") {
            page.locator("input.new").fill(title)
            page.locator("input.new").press("Enter")
        }

        override fun toggles(title: TodoTitle) {
            page.posting { item(title).locator("input[type=checkbox]").click() }
        }

        override fun renames(title: TodoTitle, to: String) = page.verdictAt(".error") {
            item(title).locator("input.title").fill(to)
            item(title).locator("input.title").press("Tab")
        }

        override fun deletes(title: TodoTitle) {
            page.posting { item(title).locator("button[aria-label='Delete']").click() }
        }

        override fun sees() = ListSeen(
            page.locator("#todos li").all().map { it.locator("input.title").inputValue() to it.getAttribute("class").orEmpty().contains("done") },
            page.locator("#todos .remaining").innerText().removeSuffix(" left").toInt(),
        )

        private fun item(title: TodoTitle): Locator = page.locator("#todos li:has(input.title[value=\"${title.value}\"])").first()
    }
}

class TodoPlaywrightTest : TodoContract, PortBasedTest {
    override val driver = PlaywrightTodoDriver()

    @AfterEach
    fun close() = driver.close()
}
