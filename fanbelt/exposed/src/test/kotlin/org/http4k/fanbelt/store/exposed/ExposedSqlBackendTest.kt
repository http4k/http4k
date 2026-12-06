package org.http4k.fanbelt.store.exposed

import org.http4k.fanbelt.store.PagingJson
import org.http4k.fanbelt.store.SqlBackendContract
import org.http4k.fanbelt.store.postgres.PostgresDatabase
import javax.sql.DataSource

class ExposedSqlBackendTest : SqlBackendContract() {
    override fun backend(dataSource: DataSource) = ExposedBackend(dataSource, PostgresDatabase()).let { it.storage(PagingJson) to it.presence() }
}
