package org.http4k.fanbelt.store.postgres

import org.http4k.events.Events
import org.http4k.fanbelt.store.SessionLocks
import java.sql.Connection

/**
 * Locks shared by every node on one Postgres, as session advisory locks.
 */
class PostgresLocks(connect: () -> Connection, events: Events) : SessionLocks(connect, events) {
    override fun Connection.take(name: String) = advisory("pg_try_advisory_lock", name)

    override fun Connection.release(name: String) {
        advisory("pg_advisory_unlock", name)
    }
}

private fun Connection.advisory(function: String, name: String) =
    prepareStatement("select $function(hashtextextended(?, 0))").use { statement ->
        statement.setString(1, name)
        statement.executeQuery().use { it.next() && it.getBoolean(1) }
    }
