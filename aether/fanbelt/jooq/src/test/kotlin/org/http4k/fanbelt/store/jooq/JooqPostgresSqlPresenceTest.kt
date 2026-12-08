package org.http4k.fanbelt.store.jooq

import org.http4k.fanbelt.store.PagingJson
import org.http4k.fanbelt.store.SqlDatabase
import org.http4k.fanbelt.store.SqlPresenceContract
import org.http4k.fanbelt.store.postgres.PostgresTestDatabase
import javax.sql.DataSource

class JooqPostgresSqlPresenceTest : SqlPresenceContract(PostgresTestDatabase) {
    override fun storageAndPresence(dataSource: DataSource, database: SqlDatabase) = JooqBackend(dataSource, database) {}.let { it.storage(PagingJson) to it.presence() }
}
