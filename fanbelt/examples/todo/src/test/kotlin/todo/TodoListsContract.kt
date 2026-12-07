package todo

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.store.DocumentStorage
import org.http4k.fanbelt.store.Tables
import org.http4k.fanbelt.store.memory.InMemoryDocumentStorage
import org.http4k.fanbelt.testing.TestTenant
import org.http4k.fanbelt.testing.Verdict
import org.junit.jupiter.api.Test
import todo.feature.TodoFeature
import todo.feature.TodoLists
import todo.feature.Todos
import todo.store.DocumentTodos
import todo.store.SqlTodos
import todo.store.TodoStorage
import java.util.Random

/**
 * How a list is created and deleted, on each store.
 */
abstract class TodoListsContract {
    abstract val todos: (Tables, Random) -> Todos

    abstract fun storage(runtime: AppRuntime): DocumentStorage

    private val tenant by lazy { TestTenant(storage = ::storage) }
    private val todo by lazy { TodoFeature(tenant.runtime.random, todos) }
    private val lists by lazy { TodoLists(todo) }

    @Test
    fun `a new list starts with its starter todos, none of them done`() {
        tenant.given(lists.create, listOf("Milk", "Eggs"))

        assertThat(tenant.read(todo.list).map { it.title.value to it.done }, equalTo(listOf("Milk" to false, "Eggs" to false)))
    }

    @Test
    fun `a list with a blank starter todo is refused, and isn't created`() {
        assertThat(tenant.create(lists.create, listOf("Milk", " ")), equalTo(Verdict.Rejected("Title can't be blank or longer than 200 characters")))

        assertThat(tenant.execute(todo.add, "Milk"), equalTo(Verdict.Hidden))
    }

    @Test
    fun `a deleted list is gone with its todos, so a list of the same name starts empty`() {
        tenant.given(lists.create, listOf("Milk"))

        assertThat(tenant.delete(lists.delete), equalTo(Verdict.Accepted))
        assertThat(tenant.execute(todo.add, "Eggs"), equalTo(Verdict.Hidden))

        tenant.given(lists.create, emptyList())
        assertThat(tenant.read(todo.list), equalTo(emptyList()))
    }
}

class TodoListsTest : TodoListsContract() {
    override val todos = ::DocumentTodos

    override fun storage(runtime: AppRuntime) = InMemoryDocumentStorage()
}

class TodoListsSqlTest : TodoListsContract() {
    override val todos = ::SqlTodos

    override fun storage(runtime: AppRuntime) = TodoStorage(freshDatabase(), runtime)
}
