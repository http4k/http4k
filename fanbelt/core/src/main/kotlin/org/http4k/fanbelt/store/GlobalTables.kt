package org.http4k.fanbelt.store

import dev.forkhandles.values.Value
import org.http4k.fanbelt.bus.Topic
import org.http4k.fanbelt.job.JobRow
import org.http4k.fanbelt.job.JobTopic
import org.http4k.fanbelt.job.Jobs
import org.http4k.fanbelt.tenancy.TenantId
import kotlin.reflect.KClass

/**
 * Tables across every tenant.
 */
interface GlobalTables {
    operator fun <ID : Value<*>, T : Identified<ID>> invoke(name: TableName, type: KClass<T>, owner: (ID) -> TenantId): Table<ID, T>
    fun <TenantRow : Identified<TenantId>> tenants(type: KClass<TenantRow>): Table<TenantId, TenantRow> = this(Tenants.TABLE, type) { it }
    fun jobs(): Table<Topic, JobRow> = this(Jobs.TABLE, JobRow::class) { JobTopic.placed(it.value).first }
}
