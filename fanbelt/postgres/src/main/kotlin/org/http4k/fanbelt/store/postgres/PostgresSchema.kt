package org.http4k.fanbelt.store.postgres

import org.http4k.fanbelt.job.Jobs
import org.http4k.fanbelt.presence.PresenceBackend
import org.http4k.fanbelt.store.TableName
import org.http4k.fanbelt.store.Tenants

/**
 * The tables Fanbelt reads and writes on Postgres, as SQL statements for your migrations. Each runs again safely.
 */
object PostgresSchema {
    /**
     * A document table: one for each `TableName`.
     */
    fun documents(name: TableName) = listOf(
        "CREATE TABLE IF NOT EXISTS $name (tenant VARCHAR(100) NOT NULL, id TEXT NOT NULL, seq BIGSERIAL NOT NULL, doc JSONB NOT NULL, PRIMARY KEY (tenant, id))",
        "CREATE INDEX IF NOT EXISTS ${name}_tenant_seq ON $name (tenant, seq)",
    )

    /**
     * The table where Fanbelt keeps each tenant's record.
     */
    fun tenants() = documents(Tenants.TABLE)

    /**
     * The table where jobs record the work they still owe, if the app runs jobs.
     */
    fun jobs() = documents(Jobs.TABLE)

    /**
     * The presence table, when presence is kept in Postgres.
     */
    fun presence(name: TableName = PresenceBackend.TABLE) = listOf(
        "CREATE TABLE IF NOT EXISTS $name (key TEXT NOT NULL, connection VARCHAR(64) NOT NULL, who TEXT NOT NULL, expires_at BIGINT NOT NULL, value TEXT NULL, PRIMARY KEY (key, connection))",
    )
}
