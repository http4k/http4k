package todo

import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.fanbelt.tenancy.invoke
import org.http4k.server.Jetty
import todo.feature.TodoFeature
import todo.feature.TodoLists
import todo.store.DocumentTodos

fun main() {
    val runtime = AppRuntime()
    val infra = AppInfra(runtime)
    val server = App(runtime) { infra }.asServer(Jetty(0)).start()
    TodoLists(TodoFeature(runtime.random, ::DocumentTodos)).create(infra, TenantId.of("demo"), listOf("Try Fanbelt"))
    Runtime.getRuntime().addShutdownHook(Thread(server::stop))
    println("Fanbelt todos on http://localhost:${server.port()}")
}
