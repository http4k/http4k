package org.http4k.fanbelt.store.mysql

import org.http4k.fanbelt.job.Jobs
import org.http4k.fanbelt.presence.PresenceBackend
import org.http4k.fanbelt.store.TableName
import org.http4k.fanbelt.store.Tenants

/**
 * The tables Fanbelt reads and writes on MySQL, as SQL statements for your migrations. Each runs again safely.
 *
 * A key can be longer than MySQL indexes, so each table keys on a hash of it and indexes its start for lookups.
 */
object MySqlSchema {
    /**
     * A document table: one for each `TableName`.
     */
    fun documents(name: TableName) =
        table(name, "CONSTRAINT ${name}_tenant FOREIGN KEY (tenant) REFERENCES ${Tenants.TABLE} (tenant) ON DELETE CASCADE")

    /**
     * The table where Fanbelt keeps each tenant's record: one row for each tenant.
     */
    fun tenants() = table(Tenants.TABLE, "UNIQUE KEY ${Tenants.TABLE}_tenant (tenant)")

    /**
     * The table where jobs record the work they still owe, if the app runs jobs.
     */
    fun jobs() = documents(Jobs.TABLE)

    /**
     * The presence table, when presence is kept in MySQL.
     */
    fun presence(name: TableName = PresenceBackend.TABLE) = listOf(
        "CREATE TABLE IF NOT EXISTS $name (" +
            "`key` TEXT CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL, " +
            "key_hash BINARY(32) AS (UNHEX(SHA2(`key`, 256))) STORED NOT NULL, " +
            "connection VARCHAR(64) NOT NULL, " +
            "who TEXT CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL, " +
            "expires_at BIGINT NOT NULL, " +
            "value TEXT NULL, " +
            "PRIMARY KEY (key_hash, connection), KEY ${name}_key (`key`(255)))",
    )

    /**
     * The table that queues each tenant's writes.
     */
    fun locks() = listOf(
        "CREATE TABLE IF NOT EXISTS fanbelt_locks (tenant VARCHAR(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL PRIMARY KEY)",
    )

    private fun table(name: TableName, tenantKey: String) = listOf(
        "CREATE TABLE IF NOT EXISTS $name (" +
            "tenant VARCHAR(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL, " +
            "id TEXT CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL, " +
            "id_hash BINARY(32) AS (UNHEX(SHA2(id, 256))) STORED NOT NULL, " +
            "seq BIGINT NOT NULL AUTO_INCREMENT, " +
            "doc JSON NOT NULL, " +
            "PRIMARY KEY (tenant, id_hash), UNIQUE KEY ${name}_seq (seq), KEY ${name}_tenant_seq (tenant, seq), KEY ${name}_tenant_id (tenant, id(255)), $tenantKey)",
    )
}
