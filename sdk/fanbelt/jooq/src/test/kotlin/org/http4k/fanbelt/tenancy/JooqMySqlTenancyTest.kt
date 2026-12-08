package org.http4k.fanbelt.tenancy

import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.store.jooq.JooqBackend
import org.http4k.fanbelt.store.mysql.MySqlTestDatabase
import org.http4k.format.AutoMarshallingJson

class JooqMySqlTenancyTest : SqlTenancyContract() {
    override fun storage(runtime: AppRuntime, json: AutoMarshallingJson<*>) = JooqBackend(MySqlTestDatabase.dataSource(), MySqlTestDatabase.database, runtime.events).storage(json)
}
