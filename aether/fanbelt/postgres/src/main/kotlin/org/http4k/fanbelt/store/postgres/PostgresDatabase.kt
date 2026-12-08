package org.http4k.fanbelt.store.postgres

import dev.forkhandles.tx.RetryPolicy
import org.http4k.events.Events
import org.http4k.fanbelt.store.Isolation.RepeatableRead
import org.http4k.fanbelt.store.LockKey
import org.http4k.fanbelt.store.SqlDatabase
import org.http4k.fanbelt.tenancy.TenantId
import java.sql.Connection
import java.sql.SQLException

/**
 * Postgres, with writes locked by [locking], and a refused transaction run again as [retryPolicy] allows. Create its tables with [PostgresSchema].
 */
class PostgresDatabase(
    private val locking: WriteLocking = TenantLocking,
    override val retryPolicy: RetryPolicy = SqlDatabase.RETRY,
) : SqlDatabase {
    override val writeIsolation = locking.isolation
    override val readIsolation = RepeatableRead
    override val documents = PostgresDocumentSql

    override fun bind(connection: Connection, tenant: TenantId) = connection.statement("select set_config('fanbelt.tenant', ?, true)", tenant.value)

    override fun lock(connection: Connection, tenant: TenantId, key: LockKey?) = locking.lock(connection, tenant, key)

    override val beginsAtClaim get() = locking.beginsAtClaim

    override fun lockThenBegin(connection: Connection, tenant: TenantId, key: LockKey?, begin: () -> Unit) = locking.lockThenBegin(connection, tenant, key, begin)

    override fun retryable(sqlState: String?) = sqlState in setOf("40001", "40P01")

    override fun missingTenant(failure: SQLException) = failure.sqlState == "23503"

    override fun locks(connect: () -> Connection, events: Events) = PostgresLocks(connect, events)
}

internal fun Connection.statement(sql: String, vararg keys: String) = prepareStatement(sql).use { statement ->
    keys.forEachIndexed { index, key -> statement.setString(index + 1, key) }
    statement.execute()
    Unit
}
