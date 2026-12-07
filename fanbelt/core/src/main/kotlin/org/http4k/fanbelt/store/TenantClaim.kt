package org.http4k.fanbelt.store

import org.http4k.fanbelt.tenancy.TenantId

/**
 * How a transaction takes each tenant it touches.
 */
fun interface TenantClaim {
    fun claim(tenant: TenantId, key: LockKey?)

    companion object {
        /**
         * A read: it may touch any tenant, and locks nothing.
         */
        val AnyTenant = TenantClaim { _, _ -> }

        /**
         * A write: it belongs to the first tenant it touches, and [lock]s it each time.
         */
        fun OneTenant(lock: (TenantId, LockKey?) -> Unit): TenantClaim {
            var owner: TenantId? = null
            return TenantClaim { tenant, key ->
                check(owner == null || owner == tenant) { "A write belongs to one tenant: it has $owner, so it can't also write $tenant" }
                if (owner == null || key != null) lock(tenant, key)
                owner = tenant
            }
        }
    }
}
