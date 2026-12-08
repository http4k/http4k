package org.http4k.fanbelt.store.exposed

import org.http4k.fanbelt.store.SqlDatabase
import org.http4k.fanbelt.store.postgres.PostgresStorageContract
import org.http4k.format.Moshi
import javax.sql.DataSource

class ExposedPostgresStorageTest : PostgresStorageContract() {
    override fun storage(dataSource: DataSource, database: SqlDatabase) = ExposedBackend(dataSource, database) {}.storage(Moshi)
}
