package org.http4k.fanbelt.tenancy

import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.store.jooq.JooqBackend
import org.http4k.fanbelt.store.postgres.PostgresTestDatabase
import org.http4k.format.AutoMarshallingJson

class JooqPostgresTenancyTest : SqlTenancyContract() {
    override fun storage(runtime: AppRuntime, json: AutoMarshallingJson<*>) = JooqBackend(PostgresTestDatabase.dataSource(), PostgresTestDatabase.database, runtime.events).storage(json)
}
