package org.http4k.fanbelt.job

import org.http4k.fanbelt.bus.Topic
import org.http4k.fanbelt.store.Cursor
import org.http4k.fanbelt.store.Identified
import org.http4k.fanbelt.store.Rows
import org.http4k.fanbelt.store.Tables
import org.http4k.fanbelt.store.Tenants
import org.http4k.fanbelt.tenancy.TenantId

internal data class JobRow(override val id: Topic, val named: Int = 1) : Identified<Topic>

/**
 * The job keys a tenant still owes. Each row is keyed by its topic placed in the tenant, so recovery reads every tenant's rows in pages.
 */
internal class JobTables(tables: Tables, private val tenant: TenantId) {
    private val rows = tables(Jobs.TABLE, JobRow::class)

    fun record(topics: Set<Topic>) = topics
        .filterIsInstance<JobTopic>()
        .forEach { topic ->
            if (rows.get(topic.row) == null) {
                rows.insert(JobRow(topic.row))
            } else {
                rows.update(topic.row) { it.copy(named = it.named + 1) }
            }
        }

    fun named(topic: JobTopic) = rows.get(topic.row)?.named

    fun done(topic: JobTopic, named: Int): Boolean {
        val row = rows.get(topic.row) ?: return true
        if (row.named != named) return false
        rows.delete(topic.row)
        return true
    }

    private val JobTopic.row get() = placedIn(tenant.value)

    companion object {
        fun recorded(tenants: Tenants, after: Cursor?): Rows<Pair<TenantId, JobTopic>> =
            tenants.page(Jobs.TABLE, JobRow::class, after, RECOVERY_PAGE).let { rows -> Rows(rows.items.map { JobTopic.placed(it.id.value) }, rows.next) }
    }
}

private const val RECOVERY_PAGE = 100
