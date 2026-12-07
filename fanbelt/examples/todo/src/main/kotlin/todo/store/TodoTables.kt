package todo.store

import org.http4k.fanbelt.store.TableName
import org.http4k.fanbelt.store.Tables
import org.http4k.fanbelt.store.invoke
import todo.domain.Todo
import todo.domain.TodoId

class TodoTables(tables: Tables) {
    val todos = tables<TodoId, Todo>(TODOS)

    companion object {
        val TODOS = TableName.of("todos")
        val all = setOf(TODOS)
    }
}