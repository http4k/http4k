package org.http4k.fanbelt.store.exposed

import org.http4k.fanbelt.store.SqlDatabase
import org.http4k.fanbelt.store.SqlTenantContract
import org.http4k.fanbelt.store.mysql.MySqlTestDatabase
import org.http4k.format.Moshi
import javax.sql.DataSource

class ExposedMySqlTenantTest : SqlTenantContract(MySqlTestDatabase) {
    override fun storage(dataSource: DataSource, database: SqlDatabase) = ExposedBackend(dataSource, database).storage(Moshi)
}
