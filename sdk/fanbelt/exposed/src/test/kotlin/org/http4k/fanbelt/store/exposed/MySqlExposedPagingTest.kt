package org.http4k.fanbelt.store.exposed

import org.http4k.fanbelt.store.PagingContract
import org.http4k.fanbelt.store.PagingJson
import org.http4k.fanbelt.store.mysql.MySqlTestDatabase

class MySqlExposedPagingTest : PagingContract() {
    override val storage = ExposedBackend(MySqlTestDatabase.dataSource(), MySqlTestDatabase.database) {}.storage(PagingJson)
}
