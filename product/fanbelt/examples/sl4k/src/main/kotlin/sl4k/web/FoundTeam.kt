package sl4k.web

import dev.forkhandles.values.parseOrNull
import org.http4k.core.Method.POST
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.BAD_REQUEST
import org.http4k.core.Status.Companion.CONFLICT
import org.http4k.core.Status.Companion.SEE_OTHER
import org.http4k.core.body.form
import org.http4k.fanbelt.feature.Changes
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.fanbelt.tenancy.Workspace
import org.http4k.fanbelt.tenancy.create
import org.http4k.lens.location
import org.http4k.routing.bind
import sl4k.domain.ChannelName
import sl4k.domain.Founding
import sl4k.feature.Teams

/**
 * Founds a team with its first channels, then goes there.
 */
fun FoundTeam(workspace: Workspace, teams: Teams) = "/teams" bind POST to { request ->
    val team = TenantId.parseOrNull(request.form("team").orEmpty().trim())
    val channels = request.form().filter { it.first == "channel" }.mapNotNull { (_, name) -> name?.let(ChannelName::parseOrNull) }
    when {
        team == null || channels.isEmpty() -> Response(BAD_REQUEST)
        else -> when (workspace.create(teams.create, team, Founding(channels))) {
            is Changes -> Response(SEE_OTHER).location(workspace.uri(team))
            else -> Response(CONFLICT)
        }
    }
}

/**
 * The request that founds a team with its first channels.
 */
fun foundTeam(team: TenantId, vararg channels: ChannelName) =
    channels.fold(Request(POST, "/teams").form("team", team.value)) { request, channel -> request.form("channel", channel.value) }
