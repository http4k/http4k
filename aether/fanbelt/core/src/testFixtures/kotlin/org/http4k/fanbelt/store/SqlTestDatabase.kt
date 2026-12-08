package org.http4k.fanbelt.store

import javax.sql.DataSource

interface SqlTestDatabase {
    fun dataSource(): DataSource

    val database: SqlDatabase
}
