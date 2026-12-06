package org.http4k.fanbelt.job

import org.http4k.fanbelt.store.SqlDatabase
import org.http4k.fanbelt.store.exposed.ExposedBackend
import org.http4k.fanbelt.store.mysql.MySqlTestDatabase
import org.http4k.format.AutoMarshallingJson
import javax.sql.DataSource

class ExposedMySqlJobsTest : SqlJobsContract(MySqlTestDatabase) {
    override fun storage(dataSource: DataSource, database: SqlDatabase, json: AutoMarshallingJson<*>) = ExposedBackend(dataSource, database) {}.storage(json)
}
