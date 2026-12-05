package org.http4k.fanbelt.store.postgres

import org.http4k.fanbelt.store.TableName
import org.http4k.fanbelt.store.notes
import org.http4k.fanbelt.store.stamped
import org.http4k.fanbelt.store.tagged
import org.http4k.fanbelt.store.whispers
import org.testcontainers.postgresql.PostgreSQLContainer
import java.sql.DriverManager

/**
 * A Postgres with the test tables, created from [PostgresSchema].
 */
val postgresUrl: String by lazy {
    val postgres = PostgreSQLContainer("postgres:17-alpine")
        .withEnv("POSTGRES_HOST_AUTH_METHOD", "trust")
        .withEnv("POSTGRES_INITDB_ARGS", "--locale-provider=icu --icu-locale=en-US")
        .withUrlParam("user", "test")
    postgres.start()
    postgres.jdbcUrl.also(::provision)
}

private fun provision(url: String) = DriverManager.getConnection(url).use { connection ->
    val tables = listOf(notes, tagged, stamped, whispers, TableName.of("fanbelt_jobs"))
    connection.createStatement().use { statement ->
        (tables.flatMap(PostgresSchema::documents) + PostgresSchema.presence()).forEach(statement::execute)
    }
}
