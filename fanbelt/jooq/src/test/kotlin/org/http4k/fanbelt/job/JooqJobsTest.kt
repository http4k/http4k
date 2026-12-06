package org.http4k.fanbelt.job

import org.http4k.fanbelt.store.jooq.JooqBackend
import org.http4k.fanbelt.store.postgres.PostgresDatabase
import org.http4k.format.AutoMarshallingJson
import javax.sql.DataSource

class JooqJobsTest : PostgresJobsContract() {
    override fun storage(dataSource: DataSource, json: AutoMarshallingJson<*>) = JooqBackend(dataSource, PostgresDatabase()).storage(json)
}
