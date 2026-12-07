package sl4k

import org.http4k.fanbelt.feature.Outcome
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.tenancy.Tenant
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.fanbelt.tenancy.invoke
import sl4k.domain.ChannelName
import sl4k.domain.Founding
import sl4k.feature.Teams

/**
 * Founds a team on the infra an app runs on.
 */
fun foundTeam(infra: AppInfra, runtime: AppRuntime, team: TenantId, vararg channels: ChannelName) {
    Teams(infra, runtime).found(team, Founding(channels.toList()))
}

/**
 * Creates a test tenant by founding its team.
 */
fun founding(vararg channels: ChannelName): (AppInfra, TenantId) -> Outcome<Tenant> = { infra, team -> Teams(infra, infra.runtime).found(team, Founding(channels.toList())) }
