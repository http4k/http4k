package org.http4k.fanbelt.store.mysql

import org.http4k.fanbelt.store.listed
import org.http4k.fanbelt.store.notes
import org.http4k.fanbelt.store.stamped
import org.http4k.fanbelt.store.tagged
import org.http4k.fanbelt.store.theatres
import org.http4k.fanbelt.store.whispers
import org.testcontainers.mysql.MySQLContainer
import java.sql.DriverManager

/**
 * A MySQL with the test tables, created from [MySqlSchema].
 */
val mysqlUrl: String by lazy {
    val mysql = MySQLContainer("mysql:8.4")
        .withUrlParam("user", "test")
        .withUrlParam("password", "test")
    mysql.start()
    mysql.jdbcUrl.also(::provision)
}

private fun provision(url: String) = DriverManager.getConnection(url).use { connection ->
    val tables = listOf(notes, listed, tagged, stamped, whispers, theatres)
    connection.createStatement().use { statement ->
        (MySqlSchema.tenants() + tables.flatMap(MySqlSchema::documents) + MySqlSchema.jobs() + MySqlSchema.presence() + MySqlSchema.locks() + LEDGER).forEach(statement::execute)
    }
}

/**
 * A table of the app's own, which refers to its tenant.
 */
private const val LEDGER = "CREATE TABLE IF NOT EXISTS ledger (tenant VARCHAR(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL, entry VARCHAR(100) NOT NULL, " +
    "CONSTRAINT ledger_tenant FOREIGN KEY (tenant) REFERENCES fanbelt_tenants (tenant) ON DELETE CASCADE)"
