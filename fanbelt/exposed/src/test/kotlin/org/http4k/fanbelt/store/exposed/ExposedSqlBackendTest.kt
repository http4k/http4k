package org.http4k.fanbelt.store.exposed

import org.http4k.fanbelt.presence.exposed.ExposedPresenceBackend
import org.http4k.fanbelt.store.PagingJson
import org.http4k.fanbelt.store.SqlBackendContract
import org.http4k.fanbelt.store.postgres.PostgresDatabase
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import javax.sql.DataSource

class ExposedSqlBackendTest : SqlBackendContract() {
    override fun backend(dataSource: DataSource) = Database.connect(dataSource).let { db ->
        ExposedDocumentStorage(db, PagingJson, PostgresDatabase()) to ExposedPresenceBackend(db)
    }
}
