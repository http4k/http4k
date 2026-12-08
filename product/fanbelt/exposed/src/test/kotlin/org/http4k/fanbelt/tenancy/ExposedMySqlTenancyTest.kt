package org.http4k.fanbelt.tenancy

import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.store.exposed.ExposedBackend
import org.http4k.fanbelt.store.mysql.MySqlTestDatabase
import org.http4k.format.AutoMarshallingJson

class ExposedMySqlTenancyTest : SqlTenancyContract() {
    override fun storage(runtime: AppRuntime, json: AutoMarshallingJson<*>) = ExposedBackend(MySqlTestDatabase.dataSource(), MySqlTestDatabase.database, runtime.events).storage(json)
}
