package sl4k

import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.fanbelt.tenancy.invoke
import org.http4k.fanbelt.testing.TestTenant
import org.http4k.fanbelt.testing.infrastructure.TestRuntime
import sl4k.domain.ChannelName
import sl4k.domain.Founding
import sl4k.feature.Teams

/**
 * Founds a team on the infra an app runs on.
 */
fun createTeam(infra: AppInfra, runtime: AppRuntime, team: TenantId, vararg channels: ChannelName) {
    Teams(runtime).create(infra, team, Founding(channels.toList()))
}

/**
 * A test tenant whose team is created with the channels.
 */
fun TestTeam(vararg channels: ChannelName, runtime: TestRuntime = TestRuntime()) = TestTenant(runtime, Teams(runtime).create, Founding(channels.toList()))
