package org.http4k.fanbelt.store.postgres

import org.http4k.fanbelt.presence.exposed.ExposedPresenceBackend
import org.http4k.fanbelt.presence.exposed.PresenceTable
import org.http4k.fanbelt.store.PagingJson
import org.http4k.fanbelt.store.SqlBackendContract
import org.http4k.fanbelt.store.exposed.provisioned
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import javax.sql.DataSource

class ExposedSqlBackendTest : SqlBackendContract() {
    override fun backend(dataSource: DataSource) = Database.connect(dataSource).let { db ->
        transaction(db) { SchemaUtils.create(PresenceTable()) }
        PostgresDocumentStorage(provisioned(db, PostgresDocumentStorage::schema), PagingJson) to ExposedPresenceBackend(db)
    }
}
