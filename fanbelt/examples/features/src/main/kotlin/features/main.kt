package features

import org.http4k.core.Uri
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.fanbelt.tenancy.create
import org.http4k.server.Jetty
import org.http4k.server.uri

fun main() {
    val runtime = AppRuntime()
    val infra = AppInfra(runtime)
    val statusService = StandInStatusService().start()
    val server = App(runtime, { infra }, statusService = statusService.uri()).asServer(Jetty(0)).start()
    Spaces(infra).create(Space(TenantId.of("demo"), runtime.clock.instant()))
    StandInCi(Uri.of("http://localhost:${server.port()}/spaces/demo/"))
    println("Fanbelt features on http://localhost:${server.port()}")
}
