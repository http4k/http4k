package org.http4k.fanbelt.store

import javax.sql.DataSource

/**
 * A SQL database the SQL contracts run against: a data source over its test tables, and the [SqlDatabase] that describes it.
 */
interface SqlTestDatabase {
    fun dataSource(): DataSource

    val database: SqlDatabase
}
