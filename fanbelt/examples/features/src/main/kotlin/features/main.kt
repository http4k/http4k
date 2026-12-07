package features

import org.http4k.core.Uri
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.tenancy.PlainTenancy
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.fanbelt.tenancy.invoke
import org.http4k.server.Jetty
import org.http4k.server.uri

fun main() {
    val runtime = AppRuntime()
    val infra = AppInfra(runtime)
    val statusService = StandInStatusService().start()
    val server = App(runtime, { infra }, statusService = statusService.uri()).asServer(Jetty(0)).start()
    PlainTenancy.create(infra, TenantId.of("demo"))
    StandInCi(Uri.of("http://localhost:${server.port()}/spaces/demo/"))
    println("Fanbelt features on http://localhost:${server.port()}")
}
