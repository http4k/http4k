package org.http4k.fanbelt.store

import org.http4k.events.Events
import java.sql.Connection
import java.sql.SQLException
import java.util.concurrent.ConcurrentHashMap

/**
 * Locks shared by every node on one SQL database. A node holds them all on one session connection, opened again if it drops; the database says how a session takes and releases one.
 */
abstract class SessionLocks(private val connect: () -> Connection, private val events: Events) : Locks {
    private var session: Connection? = null

    private val held = ConcurrentHashMap.newKeySet<String>()

    /**
     * Takes the lock [name] for this session if no other session holds it, without waiting.
     */
    protected abstract fun Connection.take(name: String): Boolean

    protected abstract fun Connection.release(name: String)

    override fun invoke(name: String, block: () -> Unit): Boolean {
        if (!held.add(name)) return false
        try {
            return acrossNodes(name, block)
        } finally {
            held.remove(name)
        }
    }

    private fun acrossNodes(name: String, block: () -> Unit): Boolean {
        if (!lock(name)) return false
        try {
            block()
        } finally {
            unlock(name)
        }
        return true
    }

    @Synchronized
    private fun lock(name: String) = onSession { it.take(name) }

    @Synchronized
    private fun unlock(name: String) {
        runCatching { onSession { it.release(name) } }.onFailure { events(LockReleaseFailed(name, it)) }
    }

    private fun <R> onSession(work: (Connection) -> R) = try {
        work(session())
    } catch (e: SQLException) {
        session?.runCatching { close() }
        session = null
        work(session()).also { events(LockSessionReopened(e)) }
    }

    private fun session() = session ?: connect().also { session = it }
}
