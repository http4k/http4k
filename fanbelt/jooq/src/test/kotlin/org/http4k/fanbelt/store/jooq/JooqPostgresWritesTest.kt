package org.http4k.fanbelt.store.jooq

import org.http4k.fanbelt.store.SqlDatabase
import org.http4k.fanbelt.store.SqlWritesContract
import org.http4k.fanbelt.store.postgres.PostgresTestDatabase
import org.http4k.format.Moshi
import javax.sql.DataSource

class JooqPostgresWritesTest : SqlWritesContract(PostgresTestDatabase) {
    override fun storage(dataSource: DataSource, database: SqlDatabase) = JooqBackend(dataSource, database) {}.storage(Moshi)
}
