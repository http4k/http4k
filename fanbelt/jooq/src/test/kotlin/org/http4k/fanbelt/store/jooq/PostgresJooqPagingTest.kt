package org.http4k.fanbelt.store.jooq

import org.http4k.fanbelt.store.PagingContract
import org.http4k.fanbelt.store.PagingJson

class PostgresJooqPagingTest : PagingContract() {
    override val storage = postgres().storage(PagingJson)
}
