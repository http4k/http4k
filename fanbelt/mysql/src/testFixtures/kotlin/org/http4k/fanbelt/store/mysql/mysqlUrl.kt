package org.http4k.fanbelt.store.mysql

import org.http4k.fanbelt.store.TableName
import org.http4k.fanbelt.store.notes
import org.http4k.fanbelt.store.stamped
import org.http4k.fanbelt.store.tagged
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
    val tables = listOf(notes, tagged, stamped, whispers, TableName.of("fanbelt_jobs"))
    connection.createStatement().use { statement ->
        (tables.flatMap(MySqlSchema::documents) + MySqlSchema.presence() + MySqlSchema.locks()).forEach(statement::execute)
    }
}
