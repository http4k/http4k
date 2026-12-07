package features

import features.builds.BuildLog
import features.grid.GridTables
import features.notes.Noticeboard
import features.rooms.Rooms
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.tenancy.PlainTenancy

/**
 * Every team's space.
 */
fun Spaces(infra: AppInfra) = PlainTenancy(infra)

val SPACE_TABLES = setOf(GridTables.CELLS, BuildLog.BUILDS, Noticeboard.NOTES, Rooms.ROOMS, Rooms.LINES, Rooms.SEEN)
