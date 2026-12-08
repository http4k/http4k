package sl4k

import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.server.Jetty
import sl4k.domain.ChannelName
import sl4k.web.foundTeam

fun main() {
    val app = App(AppRuntime())
    val server = app.asServer(Jetty(9001)).start()
    app.handler.http!!(foundTeam(TenantId.of("demo"), ChannelName.of("general"), ChannelName.of("random")))
    Runtime.getRuntime().addShutdownHook(Thread { server.stop() })
    println("sl4k on http://localhost:${server.port()}/teams/demo/")
}
