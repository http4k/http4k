package org.http4k.fanbelt.store.jooq

import org.http4k.fanbelt.store.SqlDatabase
import org.http4k.fanbelt.store.SqlTenantContract
import org.http4k.fanbelt.store.postgres.PostgresTestDatabase
import org.http4k.format.Moshi
import javax.sql.DataSource

class JooqPostgresTenantTest : SqlTenantContract(PostgresTestDatabase) {
    override fun storage(dataSource: DataSource, database: SqlDatabase) = JooqBackend(dataSource, database).storage(Moshi)
}
