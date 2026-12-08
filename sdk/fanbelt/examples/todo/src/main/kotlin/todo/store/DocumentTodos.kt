package todo.store

import dev.forkhandles.values.random
import org.http4k.fanbelt.store.TableName
import org.http4k.fanbelt.store.Tables
import org.http4k.fanbelt.store.invoke
import todo.domain.Todo
import todo.domain.TodoId
import todo.domain.TodoTitle
import todo.feature.Todos
import java.util.Random

/**
 * Todos kept in Fanbelt's document table.
 */
class DocumentTodos(tables: Tables, private val random: Random) : Todos {
    private val todos = tables<TodoId, Todo>(TODOS)

    override fun all() = todos.page().items

    override fun add(title: TodoTitle) {
        todos.insert(Todo(TodoId.random(random), title))
    }

    override fun toggle(id: TodoId) {
        todos.update(id) { it.copy(done = !it.done) }
    }

    override fun rename(id: TodoId, title: TodoTitle) {
        todos.update(id) { it.copy(title = title) }
    }

    override fun delete(id: TodoId) {
        todos.delete(id)
    }

    companion object {
        val TODOS = TableName.of("todos")
    }
}
