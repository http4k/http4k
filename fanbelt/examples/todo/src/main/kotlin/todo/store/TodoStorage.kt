package todo.store

import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.store.jooq.JooqBackend
import org.http4k.fanbelt.store.postgres.PostgresDatabase
import javax.sql.DataSource

/**
 * Fanbelt's storage on the app's Postgres, which hands the app's own SQL the transaction's connection.
 */
fun TodoStorage(dataSource: DataSource, runtime: AppRuntime) = JooqBackend(dataSource, PostgresDatabase(), runtime.events).storage(TodoJson)
