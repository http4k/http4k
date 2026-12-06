package org.http4k.fanbelt.store.jooq

import org.http4k.fanbelt.store.DocumentStorageContract
import org.http4k.fanbelt.store.PagingJson

class PostgresJooqDocumentStorageTest : DocumentStorageContract() {
    override val storage = postgres().storage(PagingJson)
}
