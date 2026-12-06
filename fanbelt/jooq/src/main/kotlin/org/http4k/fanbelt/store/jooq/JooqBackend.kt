package org.http4k.fanbelt.store.jooq

import org.http4k.events.Events
import org.http4k.fanbelt.presence.PresenceBackend
import org.http4k.fanbelt.presence.jooq.JooqPresenceBackend
import org.http4k.fanbelt.store.DocumentStorage
import org.http4k.fanbelt.store.SqlDatabase
import org.http4k.fanbelt.store.TableName
import org.http4k.format.AutoMarshallingJson
import javax.sql.DataSource

/**
 * The jOOQ database backend: storage, and presence if the app keeps it in SQL, over one [dataSource], reporting what it recovers from to [events]. Presence joins a storage read's transaction, so a read uses one connection.
 */
class JooqBackend(private val dataSource: DataSource, private val database: SqlDatabase, private val events: Events) {
    fun storage(json: AutoMarshallingJson<*>): DocumentStorage = JooqDocumentStorage(dataSource, json, database, events)

    fun presence(table: TableName = TableName.of("fanbelt_presence")): PresenceBackend = JooqPresenceBackend(dataSource, table)
}
