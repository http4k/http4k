package org.http4k.fanbelt.store.jooq

import org.http4k.fanbelt.store.DocumentStorage
import org.http4k.fanbelt.store.SqlDatabase
import org.http4k.format.AutoMarshallingJson
import javax.sql.DataSource

/**
 * The jOOQ database backend: storage over one [dataSource].
 */
class JooqBackend(private val dataSource: DataSource, private val database: SqlDatabase) {
    fun storage(json: AutoMarshallingJson<*>): DocumentStorage = JooqDocumentStorage(dataSource, json, database)
}
