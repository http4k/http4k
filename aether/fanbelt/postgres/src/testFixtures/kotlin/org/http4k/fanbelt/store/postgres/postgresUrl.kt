package org.http4k.fanbelt.store.postgres

import org.http4k.fanbelt.store.listed
import org.http4k.fanbelt.store.notes
import org.http4k.fanbelt.store.stamped
import org.http4k.fanbelt.store.tagged
import org.http4k.fanbelt.store.theatres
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
    val tables = listOf(notes, listed, tagged, stamped, whispers, theatres)
    connection.createStatement().use { statement ->
        (PostgresSchema.tenants() + tables.flatMap(PostgresSchema::documents) + PostgresSchema.jobs() + PostgresSchema.presence() + LEDGER).forEach(statement::execute)
    }
}

/**
 * A table of the app's own, which refers to its tenant.
 */
private const val LEDGER = "CREATE TABLE IF NOT EXISTS ledger (tenant VARCHAR(100) NOT NULL REFERENCES fanbelt_tenants (tenant) ON DELETE CASCADE, entry VARCHAR(100) NOT NULL)"
