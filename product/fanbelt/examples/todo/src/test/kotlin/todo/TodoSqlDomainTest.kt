package todo

import todo.store.SqlTodos
import todo.store.TodoStorage

class TodoSqlDomainTest : TodoContract {
    override val driver = DomainTodoDriver(::SqlTodos) { TodoStorage(freshDatabase(), it) }
}
