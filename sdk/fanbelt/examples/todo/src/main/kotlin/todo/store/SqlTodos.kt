package todo.store

import dev.forkhandles.values.random
import org.http4k.fanbelt.store.Tables
import org.http4k.fanbelt.store.sql
import todo.domain.Todo
import todo.domain.TodoId
import todo.domain.TodoTitle
import todo.feature.Todos
import java.util.Random
import java.util.UUID

/**
 * Todos kept in the app's own `todos` table, through the transaction's JDBC connection. Each statement filters by the tenant.
 */
class SqlTodos(private val tables: Tables, private val random: Random) : Todos {
    override fun all() = tables.sql { sql ->
        sql.connection.query("SELECT id, title, done FROM todos WHERE tenant = ? ORDER BY seq", sql.tenant.value) { row ->
            Todo(TodoId.of(row.getObject("id", UUID::class.java)), TodoTitle.of(row.getString("title")), row.getBoolean("done"))
        }
    }

    override fun add(title: TodoTitle) = tables.sql { sql ->
        sql.connection.update("INSERT INTO todos (tenant, id, title, done) VALUES (?, ?, ?, FALSE)", sql.tenant.value, TodoId.random(random).value, title.value)
    }

    override fun toggle(id: TodoId) = tables.sql { sql ->
        sql.connection.update("UPDATE todos SET done = NOT done WHERE tenant = ? AND id = ?", sql.tenant.value, id.value)
    }

    override fun rename(id: TodoId, title: TodoTitle) = tables.sql { sql ->
        sql.connection.update("UPDATE todos SET title = ? WHERE tenant = ? AND id = ?", title.value, sql.tenant.value, id.value)
    }

    override fun delete(id: TodoId) = tables.sql { sql ->
        sql.connection.update("DELETE FROM todos WHERE tenant = ? AND id = ?", sql.tenant.value, id.value)
    }
}
