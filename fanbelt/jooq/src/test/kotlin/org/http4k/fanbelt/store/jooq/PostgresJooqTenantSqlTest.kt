package org.http4k.fanbelt.store.jooq

import org.http4k.fanbelt.store.exposed.ExposedBackend
import org.http4k.fanbelt.store.postgres.PostgresDatabase
import org.http4k.fanbelt.store.postgres.postgresUrl
import org.http4k.format.Moshi
import org.postgresql.ds.PGSimpleDataSource

class PostgresJooqTenantSqlTest : JooqTenantSqlContract() {
    override val storage by lazy {
        ExposedBackend(PGSimpleDataSource().apply { setURL(postgresUrl) }, PostgresDatabase()).storage(Moshi)
    }
}
