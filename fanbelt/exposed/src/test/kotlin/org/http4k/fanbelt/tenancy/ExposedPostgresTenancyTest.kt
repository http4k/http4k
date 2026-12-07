package org.http4k.fanbelt.tenancy

import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.store.exposed.ExposedBackend
import org.http4k.fanbelt.store.postgres.PostgresTestDatabase
import org.http4k.format.AutoMarshallingJson

class ExposedPostgresTenancyTest : SqlTenancyContract() {
    override fun storage(runtime: AppRuntime, json: AutoMarshallingJson<*>) = ExposedBackend(PostgresTestDatabase.dataSource(), PostgresTestDatabase.database, runtime.events).storage(json)
}
