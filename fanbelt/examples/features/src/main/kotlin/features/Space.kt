package features

import features.builds.BuildLog
import features.grid.GridTables
import features.notes.Noticeboard
import features.rooms.Rooms


val SPACE_TABLES = setOf(GridTables.CELLS, BuildLog.BUILDS, Noticeboard.NOTES, Rooms.ROOMS, Rooms.LINES, Rooms.SEEN)
