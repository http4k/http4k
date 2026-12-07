package org.http4k.fanbelt.tenancy

import org.http4k.fanbelt.store.Identified
import java.time.Instant

/**
 * A tenant that exists, and when it was created. Fanbelt keeps one for each tenant; what an app keeps about a tenant is its own rows.
 */
data class Tenant(override val id: TenantId, val created: Instant) : Identified<TenantId>
