package todo

import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.tenancy.PlainTenancy
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.fanbelt.tenancy.invoke
import org.http4k.server.Jetty

fun main() {
    val runtime = AppRuntime()
    val infra = AppInfra(runtime)
    val server = App(runtime) { infra }.asServer(Jetty(0)).start()
    PlainTenancy.create(infra, TenantId.of("demo"))
    Runtime.getRuntime().addShutdownHook(Thread(server::stop))
    println("Fanbelt todos on http://localhost:${server.port()}")
}
