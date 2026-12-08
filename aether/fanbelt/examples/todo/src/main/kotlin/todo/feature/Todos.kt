package todo.feature

import todo.domain.Todo
import todo.domain.TodoId
import todo.domain.TodoTitle

/**
 * Where a list's todos are kept: Fanbelt's document table, or the app's own SQL table.
 */
interface Todos {
    fun all(): List<Todo>

    fun add(title: TodoTitle)

    fun toggle(id: TodoId)

    fun rename(id: TodoId, title: TodoTitle)

    fun delete(id: TodoId)
}
