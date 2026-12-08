package org.http4k.fanbelt.job

import org.http4k.fanbelt.bus.Interest
import org.http4k.fanbelt.bus.Topic
import org.http4k.fanbelt.tenancy.TenantId

/**
 * The topic that names one key of a job. On the bus it is `@job/tenant/key`: every tenant's keys of a job share one interest, and a wake names the tenant that owes it.
 */
internal class JobTopic private constructor(val job: String, val key: String) : Topic("@$job/$key") {
    override fun placedIn(tenant: String): Topic = of("@$job/$tenant/$key")

    companion object {
        fun of(job: String, key: String) = JobTopic(job, key)

        fun placed(value: String): Pair<TenantId, JobTopic> {
            val (job, tenant, key) = value.removePrefix("@").split('/', limit = 3)
            return TenantId.of(tenant) to JobTopic(job, key)
        }

        fun interest(job: String) = Interest.of("@$job")
    }
}
