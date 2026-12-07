package features

import features.builds.BuildLog
import features.grid.GridTables
import features.notes.Noticeboard
import features.rooms.Rooms
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.store.Identified
import org.http4k.fanbelt.tenancy.Tenancy
import org.http4k.fanbelt.tenancy.TenantId
import java.time.Instant

/**
 * A team's space: the tenant record each team has.
 */
data class Space(override val id: TenantId, val createdAt: Instant) : Identified<TenantId>

/**
 * Every space, with the tables a space's rows are in.
 */
fun Spaces(infra: AppInfra) = Tenancy<Space>(infra, SPACE_TABLES)

val SPACE_TABLES = setOf(GridTables.CELLS, BuildLog.BUILDS, Noticeboard.NOTES, Rooms.ROOMS, Rooms.LINES, Rooms.SEEN)
