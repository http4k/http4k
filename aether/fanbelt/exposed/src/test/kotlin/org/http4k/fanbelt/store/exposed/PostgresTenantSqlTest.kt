package org.http4k.fanbelt.store.exposed

import org.http4k.fanbelt.store.postgres.PostgresTestDatabase
import org.http4k.format.Moshi

class PostgresTenantSqlTest : ExposedTenantSqlContract() {
    override val storage by lazy { ExposedBackend(PostgresTestDatabase.dataSource(), PostgresTestDatabase.database) {}.storage(Moshi) }
}
