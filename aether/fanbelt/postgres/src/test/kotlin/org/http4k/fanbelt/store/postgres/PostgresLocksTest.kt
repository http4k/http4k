package org.http4k.fanbelt.store.postgres

import org.http4k.events.Events
import org.http4k.fanbelt.store.SessionLocksContract
import java.sql.Connection
import java.sql.DriverManager

class PostgresLocksTest : SessionLocksContract() {
    override fun sessionLocks(connect: () -> Connection, events: Events) = PostgresLocks(connect, events)

    override fun connect(): Connection = DriverManager.getConnection(postgresUrl)

    override fun terminate(connection: Connection) {
        val pid = connection.createStatement().use { it.executeQuery("select pg_backend_pid()").use { rows -> rows.next(); rows.getInt(1) } }
        connect().use { admin ->
            admin.prepareStatement("select pg_terminate_backend(?)").use { it.setInt(1, pid); it.executeQuery().close() }
        }
    }
}
