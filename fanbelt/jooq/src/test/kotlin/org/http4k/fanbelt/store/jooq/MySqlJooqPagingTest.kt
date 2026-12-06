package org.http4k.fanbelt.store.jooq

import org.http4k.fanbelt.store.PagingContract
import org.http4k.fanbelt.store.PagingJson

class MySqlJooqPagingTest : PagingContract() {
    override val storage = mysql().storage(PagingJson)
}
