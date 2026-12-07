package todo

import org.http4k.config.Environment
import org.http4k.config.EnvironmentKey
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.fanbelt.tenancy.invoke
import org.http4k.server.Jetty
import org.http4k.server.asServer
import org.postgresql.ds.PGSimpleDataSource
import todo.feature.TodoFeature
import todo.feature.TodoLists
import todo.store.SqlTodos
import todo.store.TodoSchema
import todo.store.TodoStorage

/**
 * The same app on Postgres, with its todos in its own SQL table: set DATABASE_URL to a JDBC URL.
 */
fun main() {
    val dataSource = PGSimpleDataSource().apply { setURL(DATABASE_URL(Environment.ENV)) }.also(TodoSchema::migrate)
    val runtime = AppRuntime()
    val infra = AppInfra(runtime) { TodoStorage(dataSource, it) }
    val server = App(runtime, ::SqlTodos) { infra }.asServer(Jetty(0)).start()
    TodoLists(TodoFeature(runtime.random, ::SqlTodos)).create(infra, TenantId.of("demo"), listOf("Try Fanbelt"))
    Runtime.getRuntime().addShutdownHook(Thread(server::stop))
    println("Fanbelt todos, on Postgres, on http://localhost:${server.port()}")
}

private val DATABASE_URL = EnvironmentKey.required("DATABASE_URL")
