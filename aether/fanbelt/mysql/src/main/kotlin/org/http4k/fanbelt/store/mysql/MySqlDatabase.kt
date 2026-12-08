package org.http4k.fanbelt.store.mysql

import dev.forkhandles.tx.RetryPolicy
import org.http4k.events.Events
import org.http4k.fanbelt.store.Isolation.ReadCommitted
import org.http4k.fanbelt.store.Isolation.RepeatableRead
import org.http4k.fanbelt.store.LockKey
import org.http4k.fanbelt.store.SqlDatabase
import org.http4k.fanbelt.tenancy.TenantId
import java.sql.Connection
import java.sql.SQLException

/**
 * MySQL, with each tenant's writes run one at a time, and a refused transaction run again as [retryPolicy] allows. Create its tables with [MySqlSchema], including [MySqlSchema.locks].
 */
class MySqlDatabase(override val retryPolicy: RetryPolicy = SqlDatabase.RETRY) : SqlDatabase {
    override val writeIsolation = ReadCommitted
    override val readIsolation = RepeatableRead
    override val documents = MySqlDocumentSql

    /**
     * Does nothing: MySQL has no row-level security.
     */
    override fun bind(connection: Connection, tenant: TenantId) = Unit

    override fun lock(connection: Connection, tenant: TenantId, key: LockKey?) =
        connection.prepareStatement("INSERT INTO fanbelt_locks (tenant) VALUES (?) ON DUPLICATE KEY UPDATE tenant = tenant").use {
            it.setString(1, tenant.value)
            it.execute()
            Unit
        }

    override fun retryable(sqlState: String?) = sqlState == "40001"

    override fun missingTenant(failure: SQLException) = failure.errorCode == 1452

    override fun locks(connect: () -> Connection, events: Events) = MySqlLocks(connect, events)
}
