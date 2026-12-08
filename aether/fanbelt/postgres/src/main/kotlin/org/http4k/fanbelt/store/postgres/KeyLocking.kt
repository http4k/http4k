package org.http4k.fanbelt.store.postgres

import org.http4k.fanbelt.store.Isolation
import org.http4k.fanbelt.store.LockKey
import org.http4k.fanbelt.tenancy.TenantId
import java.sql.Connection

/**
 * Postgres writes that lock their key, so writes to different keys of one tenant run side by side.
 */
object KeyLocking : WriteLocking {
    override val isolation = Isolation.Serializable

    override val beginsAtClaim = true

    override fun lockThenBegin(connection: Connection, tenant: TenantId, key: LockKey?, begin: () -> Unit) {
        if (key == null) return super.lockThenBegin(connection, tenant, null, begin)
        connection.outsideTransaction { statement("select pg_advisory_lock_shared(hashtext(?)); select pg_advisory_lock(hashtext(?), hashtext(?))", tenant.value, tenant.value, key.value) }
        try {
            begin()
            connection.statement(
                "select pg_advisory_xact_lock_shared(hashtext(?)); select pg_advisory_xact_lock(hashtext(?), hashtext(?)); select pg_advisory_unlock(hashtext(?), hashtext(?)); select pg_advisory_unlock_shared(hashtext(?))",
                tenant.value,
                tenant.value,
                key.value,
                tenant.value,
                key.value,
                tenant.value,
            )
        } catch (e: Exception) {
            runCatching(connection::rollback)
            runCatching { connection.unlockSession(tenant, key) }.exceptionOrNull()?.let(e::addSuppressed)
            throw e
        }
    }

    override fun lock(connection: Connection, tenant: TenantId, key: LockKey?) = when (key) {
        null -> TenantLocking.lock(connection, tenant, null)

        else -> connection.statement(
            "select pg_advisory_xact_lock_shared(hashtext(?)); select pg_advisory_xact_lock(hashtext(?), hashtext(?))",
            tenant.value,
            tenant.value,
            key.value,
        )
    }
}

private fun Connection.outsideTransaction(work: Connection.() -> Unit) {
    autoCommit = true
    try {
        work()
    } finally {
        autoCommit = false
    }
}

/**
 * A connection whose session locks can't be released is aborted, so its pool discards it and Postgres releases them.
 */
private fun Connection.unlockSession(tenant: TenantId, key: LockKey) = try {
    statement("select pg_advisory_unlock(hashtext(?), hashtext(?)); select pg_advisory_unlock_shared(hashtext(?))", tenant.value, key.value, tenant.value)
} catch (e: Exception) {
    abort(Runnable::run)
    throw e
}
