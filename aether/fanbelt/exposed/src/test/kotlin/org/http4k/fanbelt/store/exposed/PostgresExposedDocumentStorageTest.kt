package org.http4k.fanbelt.store.exposed

import org.http4k.fanbelt.store.DocumentStorageContract
import org.http4k.fanbelt.store.PagingJson
import org.http4k.fanbelt.store.postgres.PostgresTestDatabase

class PostgresExposedDocumentStorageTest : DocumentStorageContract() {
    override val storage = ExposedBackend(PostgresTestDatabase.dataSource(), PostgresTestDatabase.database) {}.storage(PagingJson)
}
