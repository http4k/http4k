package org.http4k.fanbelt.store.exposed

import org.http4k.fanbelt.store.exposed.ExposedTenantSqlContract
import org.http4k.fanbelt.store.postgres.PostgresDatabase
import org.http4k.fanbelt.store.postgres.postgresUrl
import org.http4k.format.Moshi
import org.jetbrains.exposed.v1.jdbc.Database

class PostgresTenantSqlTest : ExposedTenantSqlContract() {
    override val storage by lazy {
        ExposedDocumentStorage(Database.connect(postgresUrl), Moshi, PostgresDatabase(), {})
    }
}
