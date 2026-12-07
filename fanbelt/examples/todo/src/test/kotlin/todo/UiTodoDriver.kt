package todo

import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.store.DocumentStorage
import org.http4k.fanbelt.store.memory.InMemoryDocumentStorage
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.fanbelt.tenancy.create
import org.http4k.fanbelt.testing.Verdict
import org.http4k.fanbelt.testing.infrastructure.TestRuntime
import org.http4k.fanbelt.testing.infrastructure.TestScheduler
import org.http4k.fanbelt.testing.webdriver.toFanBeltBrowser
import org.http4k.fanbelt.testing.webdriver.verdictAt
import org.http4k.testing.toHttpHandler
import org.openqa.selenium.By
import org.openqa.selenium.WebElement
import todo.domain.TodoList
import todo.domain.TodoTitle
import java.time.Instant.ofEpochMilli

class UiTodoDriver(private val storage: DocumentStorage = InMemoryDocumentStorage()) : TodoDriver {
    private val scheduler = TestScheduler()
    private val runtime = TestRuntime(scheduler)
    private val infra = AppInfra(runtime) { storage }
    private val app = App(runtime) { infra }.apply {
        start()
        TodoLists(infra).create(TodoList(TenantId.of("acme"), ofEpochMilli(0)))
    }

    override fun user(name: String): User = UiUser()

    private inner class UiUser : User {
        private val browser = app.handler.toHttpHandler().toFanBeltBrowser(scheduler)
        private var visited = false
        private val correcting = mutableMapOf<TodoTitle, String>()

        override fun watches() = visit()

        override fun adds(title: String): Verdict {
            visit()
            browser.findElement(By.cssSelector("input.new")).run {
                clear()
                sendKeys(title)
                submit()
            }
            return browser.verdictAt(By.cssSelector(".error"))
        }

        override fun toggles(title: TodoTitle) = item(title).findElement(By.cssSelector("input[type=checkbox]")).click()

        override fun renames(title: TodoTitle, to: String): Verdict {
            val item = correcting[title]?.let { browser.findElement(By.id(it)) } ?: item(title)
            item.findElement(By.cssSelector("input.title")).run {
                clear()
                sendKeys(to)
            }
            val outcome = browser.verdictAt(By.cssSelector(".error"))
            if (outcome is Verdict.Rejected) correcting[title] = item.getAttribute("id").orEmpty() else correcting.remove(title)
            return outcome
        }

        override fun deletes(title: TodoTitle) = item(title).findElement(By.cssSelector("button[aria-label='Delete']")).click()

        override fun sees(): ListSeen {
            visit()
            return ListSeen(
                browser.findElements(By.cssSelector("#todos li")).map { it.title() to it.getAttribute("class").orEmpty().contains("done") },
                browser.findElement(By.cssSelector("#todos .remaining")).text.removeSuffix(" left").toInt(),
            )
        }

        private fun visit() {
            if (visited) return
            browser.get("http://localhost/lists/acme/")
            visited = true
        }

        private fun item(title: TodoTitle): WebElement {
            visit()
            return browser.findElements(By.cssSelector("#todos li")).first { it.title() == title.value }
        }

        private fun WebElement.title() = findElement(By.cssSelector("input.title")).getAttribute("value").orEmpty()
    }
}
