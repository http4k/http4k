package sl4k

import org.http4k.core.Method.POST
import org.http4k.core.Request
import org.http4k.core.body.form
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.server.Jetty
import sl4k.domain.ChannelName

fun main() {
    val app = App(AppRuntime())
    val server = app.asServer(Jetty(9001)).start()
    app.handler.http!!(foundTeam(TenantId.of("demo"), ChannelName.of("general"), ChannelName.of("random")))
    Runtime.getRuntime().addShutdownHook(Thread { server.stop() })
    println("sl4k on http://localhost:${server.port()}/teams/demo/")
}

/**
 * The request that founds a team with its first channels.
 */
fun foundTeam(team: TenantId, vararg channels: ChannelName) =
    channels.fold(Request(POST, "/teams").form("team", team.value)) { request, channel -> request.form("channel", channel.value) }
