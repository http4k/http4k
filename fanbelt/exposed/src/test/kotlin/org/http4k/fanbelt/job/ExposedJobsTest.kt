package org.http4k.fanbelt.job

import org.http4k.fanbelt.store.exposed.ExposedBackend
import org.http4k.fanbelt.store.postgres.PostgresDatabase
import org.http4k.format.AutoMarshallingJson
import javax.sql.DataSource

class ExposedJobsTest : PostgresJobsContract() {
    override fun storage(dataSource: DataSource, json: AutoMarshallingJson<*>) = ExposedBackend(dataSource, PostgresDatabase()).storage(json)
}
