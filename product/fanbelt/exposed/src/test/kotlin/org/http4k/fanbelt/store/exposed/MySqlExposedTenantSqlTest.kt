package org.http4k.fanbelt.store.exposed

import org.http4k.fanbelt.store.mysql.MySqlTestDatabase
import org.http4k.format.Moshi

class MySqlExposedTenantSqlTest : ExposedTenantSqlContract() {
    override val storage by lazy { ExposedBackend(MySqlTestDatabase.dataSource(), MySqlTestDatabase.database) {}.storage(Moshi) }
}
