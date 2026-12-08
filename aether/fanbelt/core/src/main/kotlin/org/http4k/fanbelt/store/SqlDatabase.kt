package org.http4k.fanbelt.store

import dev.forkhandles.tx.RetryPolicy
import dev.forkhandles.tx.increasingBackoff
import dev.forkhandles.tx.maxAttempts
import dev.forkhandles.tx.withAdditiveJitter
import org.http4k.events.Events
import org.http4k.fanbelt.tenancy.TenantId
import java.sql.Connection
import java.sql.SQLException
import java.time.Duration

/**
 * The SQL database an app's data lives in.
 */
interface SqlDatabase {
    companion object {
        val RETRY: RetryPolicy = increasingBackoff(Duration.ofMillis(50)).withAdditiveJitter().maxAttempts(5)
    }

    val writeIsolation: Isolation
    val readIsolation: Isolation

    /**
     * How this database reads and writes documents.
     */
    val documents: DocumentSql

    /**
     * Names the transaction's tenant to the database, for row-level security.
     */
    fun bind(connection: Connection, tenant: TenantId)

    /**
     * Clears the tenant that [bind] named.
     */
    fun unbind(connection: Connection) = Unit

    /**
     * Takes the lock a write holds until its transaction ends.
     */
    fun lock(connection: Connection, tenant: TenantId, key: LockKey?)

    /**
     * Whether a write's transaction begins at its first claim, so that [lockThenBegin] can lock a keyed write before the transaction's snapshot.
     */
    val beginsAtClaim: Boolean get() = false

    /**
     * Locks a keyed write that claims its tenant before it does anything else, and calls [begin] to begin its transaction.
     */
    fun lockThenBegin(connection: Connection, tenant: TenantId, key: LockKey, begin: () -> Unit) {
        begin()
        lock(connection, tenant, key)
    }

    /**
     * Whether a transaction that failed with this SQL state can run again.
     */
    fun retryable(sqlState: String?): Boolean

    /**
     * When a transaction that failed with a [retryable] state runs again, and when it gives up.
     */
    val retryPolicy: RetryPolicy get() = RETRY

    /**
     * Whether an insert failed because its row's tenant doesn't exist.
     */
    fun missingTenant(failure: SQLException): Boolean

    /**
     * Locks shared by every node on this database, reporting what they recover from to [events].
     */
    fun locks(connect: () -> Connection, events: Events): Locks
}

/**
 * For a database backend, when a transaction ends: clears the tenant and closes the connection. A connection whose tenant can't be cleared is aborted, so its pool discards it. The first failure is reported as [StorageConnectionDiscarded], then thrown.
 */
fun SqlDatabase.release(connection: Connection, events: Events, close: () -> Unit) {
    val failure = listOf({ unbindOrAbort(connection) }, close)
        .mapNotNull { step -> runCatching(step).exceptionOrNull() }
        .reduceOrNull { first, later -> first.apply { addSuppressed(later) } } ?: return
    events(StorageConnectionDiscarded(failure))
    throw failure
}

private fun SqlDatabase.unbindOrAbort(connection: Connection) = try {
    unbind(connection)
} catch (e: Exception) {
    connection.abort(Runnable::run)
    throw e
}

/**
 * Whether a SQL transaction reads or writes, and so its isolation.
 */
enum class SqlAccess(val readOnly: Boolean) {
    Read(readOnly = true),
    Write(readOnly = false),
    ;

    fun isolation(database: SqlDatabase) = if (readOnly) database.readIsolation else database.writeIsolation

    /**
     * Sets the transaction just begun on [connection] to this access, for that transaction only, so a pool has nothing to reset.
     */
    fun begin(connection: Connection, database: SqlDatabase) {
        connection.createStatement().use { it.execute("SET TRANSACTION ISOLATION LEVEL ${isolation(database).sql}, ${if (readOnly) "READ ONLY" else "READ WRITE"}") }
    }
}
