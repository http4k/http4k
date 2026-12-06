package org.http4k.fanbelt.store.exposed

import org.http4k.fanbelt.store.PagingJson
import org.http4k.fanbelt.store.SqlDatabase
import org.http4k.fanbelt.store.SqlPresenceContract
import org.http4k.fanbelt.store.postgres.PostgresTestDatabase
import javax.sql.DataSource

class ExposedPostgresSqlPresenceTest : SqlPresenceContract(PostgresTestDatabase) {
    override fun storageAndPresence(dataSource: DataSource, database: SqlDatabase) = ExposedBackend(dataSource, database) {}.let { it.storage(PagingJson) to it.presence() }
}
