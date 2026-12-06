package org.http4k.fanbelt.store.exposed

import org.http4k.events.Events
import org.http4k.fanbelt.presence.PresenceBackend
import org.http4k.fanbelt.presence.exposed.ExposedPresenceBackend
import org.http4k.fanbelt.presence.exposed.PresenceTable
import org.http4k.fanbelt.store.DocumentStorage
import org.http4k.fanbelt.store.SqlDatabase
import org.http4k.fanbelt.store.TableName
import org.http4k.format.AutoMarshallingJson
import org.jetbrains.exposed.v1.jdbc.Database
import javax.sql.DataSource

/**
 * The Exposed database backend: storage, and presence if the app keeps it in SQL, over one [dataSource], reporting what it recovers from to [events]. Presence from here joins a storage read's transaction, so a read uses one connection.
 */
class ExposedBackend(dataSource: DataSource, private val database: SqlDatabase, private val events: Events) {
    private val db = Database.connect(dataSource)

    fun storage(json: AutoMarshallingJson<*>): DocumentStorage = ExposedDocumentStorage(db, json, database, events)

    fun presence(table: TableName = TableName.of("fanbelt_presence")): PresenceBackend = ExposedPresenceBackend(db, PresenceTable(table))
}
