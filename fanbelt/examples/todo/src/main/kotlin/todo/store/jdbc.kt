package todo.store

import java.sql.Connection
import java.sql.PreparedStatement
import java.sql.ResultSet

/**
 * Runs a query with bound parameters, and reads each row it returns.
 */
fun <T> Connection.query(sql: String, vararg parameters: Any, row: (ResultSet) -> T): List<T> =
    prepare(sql, parameters).use { statement ->
        statement.executeQuery().use { results -> generateSequence { results.takeIf(ResultSet::next)?.let(row) }.toList() }
    }

/**
 * Runs an insert, update or delete with bound parameters.
 */
fun Connection.update(sql: String, vararg parameters: Any) {
    prepare(sql, parameters).use(PreparedStatement::executeUpdate)
}

private fun Connection.prepare(sql: String, parameters: Array<out Any>) =
    prepareStatement(sql).apply { parameters.forEachIndexed { index, parameter -> setObject(index + 1, parameter) } }
