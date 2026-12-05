package org.http4k.fanbelt.store.postgres

import org.http4k.fanbelt.store.Isolation
import org.http4k.fanbelt.store.LockKey
import org.http4k.fanbelt.tenancy.TenantId
import java.sql.Connection

/**
 * Postgres writes that lock their whole tenant, so a tenant's writes run one at a time.
 */
object TenantLocking : WriteLocking {
    override val isolation = Isolation.ReadCommitted

    override fun lock(connection: Connection, tenant: TenantId, key: LockKey?) =
        connection.statement("select pg_advisory_xact_lock(hashtext(?))", tenant.value)
}
