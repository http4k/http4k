package org.http4k.fanbelt.store.exposed

import org.http4k.fanbelt.store.PagingContract
import org.http4k.fanbelt.store.PagingJson
import org.http4k.fanbelt.store.postgres.PostgresDatabase
import org.http4k.fanbelt.store.postgres.postgresUrl
import org.jetbrains.exposed.v1.jdbc.Database

class PostgresPagingTest : PagingContract() {
    override val storage = ExposedDocumentStorage(Database.connect(postgresUrl), PagingJson, PostgresDatabase(), {})
}
