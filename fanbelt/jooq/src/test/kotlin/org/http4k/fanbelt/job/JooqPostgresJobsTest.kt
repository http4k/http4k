package org.http4k.fanbelt.job

import org.http4k.fanbelt.store.SqlDatabase
import org.http4k.fanbelt.store.jooq.JooqBackend
import org.http4k.fanbelt.store.postgres.PostgresTestDatabase
import org.http4k.format.AutoMarshallingJson
import javax.sql.DataSource

class JooqPostgresJobsTest : SqlJobsContract(PostgresTestDatabase) {
    override fun storage(dataSource: DataSource, database: SqlDatabase, json: AutoMarshallingJson<*>) = JooqBackend(dataSource, database) {}.storage(json)
}
