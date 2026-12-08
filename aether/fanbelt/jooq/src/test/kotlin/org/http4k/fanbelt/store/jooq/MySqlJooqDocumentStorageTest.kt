package org.http4k.fanbelt.store.jooq

import org.http4k.fanbelt.store.DocumentStorageContract
import org.http4k.fanbelt.store.PagingJson

class MySqlJooqDocumentStorageTest : DocumentStorageContract() {
    override val storage = mysql().storage(PagingJson)
}
