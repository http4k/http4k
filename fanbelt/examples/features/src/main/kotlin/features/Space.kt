package features

import features.builds.BuildLog
import features.grid.GridTables
import features.notes.Noticeboard
import features.rooms.Rooms
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.tenancy.Tenancy

/**
 * Every team's space.
 */
fun Spaces(infra: AppInfra) = Tenancy(infra)

val SPACE_TABLES = setOf(GridTables.CELLS, BuildLog.BUILDS, Noticeboard.NOTES, Rooms.ROOMS, Rooms.LINES, Rooms.SEEN)
