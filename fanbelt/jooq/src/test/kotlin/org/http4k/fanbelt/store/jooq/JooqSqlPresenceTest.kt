package org.http4k.fanbelt.store.jooq

import org.http4k.fanbelt.store.PagingJson
import org.http4k.fanbelt.store.SqlPresenceContract
import org.http4k.fanbelt.store.postgres.PostgresDatabase
import javax.sql.DataSource

class JooqSqlPresenceTest : SqlPresenceContract() {
    override fun storageAndPresence(dataSource: DataSource) = JooqBackend(dataSource, PostgresDatabase()).let { it.storage(PagingJson) to it.presence() }
}
