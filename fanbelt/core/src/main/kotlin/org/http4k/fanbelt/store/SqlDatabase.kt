package org.http4k.fanbelt.store

import org.http4k.fanbelt.tenancy.TenantId
import java.sql.Connection

/**
 * The SQL database an app's data lives in.
 */
interface SqlDatabase {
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
     * Whether a transaction that failed with this SQL state can run again.
     */
    fun retryable(sqlState: String?): Boolean

    /**
     * Locks shared by every node on this database.
     */
    fun locks(connect: () -> Connection): Locks
}

/**
 * For a database backend, when a transaction ends: clears the tenant, and aborts a connection whose tenant can't be cleared, so its pool discards it.
 */
fun SqlDatabase.unbindOrAbort(connection: Connection) = try {
    unbind(connection)
} catch (e: Exception) {
    connection.abort(Runnable::run)
    throw e
}
