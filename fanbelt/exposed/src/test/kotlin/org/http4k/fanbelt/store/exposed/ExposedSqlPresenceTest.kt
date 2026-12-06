package org.http4k.fanbelt.store.exposed

import org.http4k.fanbelt.store.PagingJson
import org.http4k.fanbelt.store.SqlPresenceContract
import org.http4k.fanbelt.store.postgres.PostgresDatabase
import javax.sql.DataSource

class ExposedSqlPresenceTest : SqlPresenceContract() {
    override fun storageAndPresence(dataSource: DataSource) = ExposedBackend(dataSource, PostgresDatabase()).let { it.storage(PagingJson) to it.presence() }
}
