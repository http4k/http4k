package org.http4k.fanbelt.store.exposed

import org.http4k.fanbelt.store.PagingContract
import org.http4k.fanbelt.store.PagingJson
import org.http4k.fanbelt.store.postgres.PostgresTestDatabase

class PostgresPagingTest : PagingContract() {
    override val storage = ExposedBackend(PostgresTestDatabase.dataSource(), PostgresTestDatabase.database) {}.storage(PagingJson)
}
