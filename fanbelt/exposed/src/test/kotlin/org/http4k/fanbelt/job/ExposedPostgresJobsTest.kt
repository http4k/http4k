package org.http4k.fanbelt.job

import org.http4k.events.Events
import org.http4k.fanbelt.store.SqlDatabase
import org.http4k.fanbelt.store.exposed.ExposedBackend
import org.http4k.fanbelt.store.postgres.PostgresTestDatabase
import org.http4k.format.AutoMarshallingJson
import javax.sql.DataSource

class ExposedPostgresJobsTest : SqlJobsContract(PostgresTestDatabase) {
    override fun storage(dataSource: DataSource, database: SqlDatabase, events: Events, json: AutoMarshallingJson<*>) = ExposedBackend(dataSource, database, events).storage(json)
}
