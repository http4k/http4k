package sl4k

import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.server.Jetty
import sl4k.domain.ChannelName

fun main() {
    val sl4k = App(AppRuntime())
    val server = sl4k.node.asServer(Jetty(9001)).start()
    createTeam(sl4k.infra, TenantId.of("demo"), ChannelName.of("general"), ChannelName.of("random"))
    Runtime.getRuntime().addShutdownHook(Thread { server.stop() })
    println("sl4k on http://localhost:${server.port()}/teams/demo/")
}
