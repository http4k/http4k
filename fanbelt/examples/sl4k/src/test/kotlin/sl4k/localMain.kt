package sl4k

import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.server.Jetty
import sl4k.domain.ChannelName

fun main() {
    val runtime = AppRuntime()
    val infra = AppInfra(runtime)
    val server = App(runtime) { infra }.asServer(Jetty(9001)).start()
    createTeam(infra, runtime, TenantId.of("demo"), ChannelName.of("general"), ChannelName.of("random"))
    Runtime.getRuntime().addShutdownHook(Thread { server.stop() })
    println("sl4k on http://localhost:${server.port()}/teams/demo/")
}
