package org.http4k.fanbelt.store.jooq

import org.http4k.events.Events
import org.http4k.fanbelt.store.SqlDatabase
import org.http4k.fanbelt.store.SqlTransactionContract
import org.http4k.fanbelt.store.postgres.PostgresTestDatabase
import org.http4k.format.Moshi
import javax.sql.DataSource

class JooqPostgresTransactionTest : SqlTransactionContract(PostgresTestDatabase) {
    override fun storage(dataSource: DataSource, database: SqlDatabase, events: Events) = JooqBackend(dataSource, database, events).storage(Moshi)
}
