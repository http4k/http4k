package todo

import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.fanbelt.tenancy.create
import org.http4k.server.Jetty
import todo.domain.TodoList

fun main() {
    val runtime = AppRuntime()
    val infra = AppInfra(runtime)
    val server = App(runtime) { infra }.asServer(Jetty(0)).start()
    TodoLists(infra).create(TodoList(TenantId.of("demo"), runtime.clock.instant()))
    Runtime.getRuntime().addShutdownHook(Thread(server::stop))
    println("Fanbelt todos on http://localhost:${server.port()}")
}
