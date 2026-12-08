package org.http4k.fanbelt.store.jooq

import org.http4k.fanbelt.store.postgres.PostgresTestDatabase

fun postgres() = JooqBackend(PostgresTestDatabase.dataSource(), PostgresTestDatabase.database) {}
