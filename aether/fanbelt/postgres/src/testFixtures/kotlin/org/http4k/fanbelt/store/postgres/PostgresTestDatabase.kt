package org.http4k.fanbelt.store.postgres

import org.http4k.fanbelt.store.SqlTestDatabase
import org.postgresql.ds.PGSimpleDataSource

/**
 * The test Postgres, with its tables made from [PostgresSchema].
 */
object PostgresTestDatabase : SqlTestDatabase {
    override fun dataSource() = PGSimpleDataSource().apply { setURL(postgresUrl) }

    override val database = PostgresDatabase()
}
