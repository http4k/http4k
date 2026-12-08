package org.http4k.fanbelt.store.jooq

import org.http4k.fanbelt.store.postgres.PostgresDatabase
import org.http4k.fanbelt.store.postgres.postgresUrl
import org.postgresql.ds.PGSimpleDataSource

fun postgres() = JooqBackend(PGSimpleDataSource().apply { setURL(postgresUrl) }, PostgresDatabase()) {}
