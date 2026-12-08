package org.http4k.fanbelt.store

import org.http4k.fanbelt.tenancy.TenantId

/**
 * A write gave a row to a tenant that doesn't exist.
 */
class TenantNotFound(val tenant: TenantId) : RuntimeException("$tenant doesn't exist")
