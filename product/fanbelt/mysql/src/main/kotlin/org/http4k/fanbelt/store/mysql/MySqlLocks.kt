package org.http4k.fanbelt.store.mysql

import org.http4k.events.Events
import org.http4k.fanbelt.store.SessionLocks
import java.sql.Connection

/**
 * Locks shared by every node on one MySQL, as named locks. A name is hashed, since MySQL takes at most 64 characters.
 */
class MySqlLocks(connect: () -> Connection, events: Events) : SessionLocks(connect, events) {
    override fun Connection.take(name: String) = named("get_lock(sha1(?), 0)", name)

    override fun Connection.release(name: String) {
        named("release_lock(sha1(?))", name)
    }
}

private fun Connection.named(call: String, name: String) =
    prepareStatement("select $call").use { statement ->
        statement.setString(1, name)
        statement.executeQuery().use { it.next() && it.getInt(1) == 1 }
    }
