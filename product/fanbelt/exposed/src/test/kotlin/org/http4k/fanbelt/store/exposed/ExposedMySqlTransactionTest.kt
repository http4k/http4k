package org.http4k.fanbelt.store.exposed

import org.http4k.events.Events
import org.http4k.fanbelt.store.SqlDatabase
import org.http4k.fanbelt.store.SqlTransactionContract
import org.http4k.fanbelt.store.mysql.MySqlTestDatabase
import org.http4k.format.Moshi
import javax.sql.DataSource

class ExposedMySqlTransactionTest : SqlTransactionContract(MySqlTestDatabase) {
    override fun storage(dataSource: DataSource, database: SqlDatabase, events: Events) = ExposedBackend(dataSource, database, events).storage(Moshi)
}
