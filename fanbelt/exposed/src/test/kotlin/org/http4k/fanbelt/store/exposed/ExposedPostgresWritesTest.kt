package org.http4k.fanbelt.store.exposed

import org.http4k.fanbelt.store.SqlDatabase
import org.http4k.fanbelt.store.postgres.PostgresWritesContract
import org.http4k.format.Moshi
import javax.sql.DataSource

class ExposedPostgresWritesTest : PostgresWritesContract() {
    override fun storage(dataSource: DataSource, database: SqlDatabase) = ExposedBackend(dataSource, database).storage(Moshi)
}
