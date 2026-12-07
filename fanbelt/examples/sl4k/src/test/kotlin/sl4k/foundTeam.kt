package sl4k

import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.fanbelt.testing.TestTenant
import sl4k.domain.ChannelName
import sl4k.domain.Founding
import sl4k.feature.Teams
import sl4k.feature.TeamsFeature

/**
 * Founds a team on the infra an app runs on.
 */
fun foundTeam(infra: AppInfra, runtime: AppRuntime, team: TenantId, vararg channels: ChannelName) {
    Teams(infra, runtime).create(team, Unit, Founding(team, channels.toList()))
}

/**
 * Founds the test tenant's team.
 */
fun TestTenant.foundsTeam(vararg channels: ChannelName) = this { given(TeamsFeature(runtime).found, Founding(id, channels.toList())) }
