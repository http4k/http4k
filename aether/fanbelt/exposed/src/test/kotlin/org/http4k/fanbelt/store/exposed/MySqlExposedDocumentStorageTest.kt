package org.http4k.fanbelt.store.exposed

import org.http4k.fanbelt.store.DocumentStorageContract
import org.http4k.fanbelt.store.PagingJson
import org.http4k.fanbelt.store.mysql.MySqlTestDatabase

class MySqlExposedDocumentStorageTest : DocumentStorageContract() {
    override val storage = ExposedBackend(MySqlTestDatabase.dataSource(), MySqlTestDatabase.database) {}.storage(PagingJson)
}
