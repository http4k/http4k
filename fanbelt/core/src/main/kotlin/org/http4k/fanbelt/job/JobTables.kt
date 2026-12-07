package org.http4k.fanbelt.job

import org.http4k.fanbelt.bus.Topic
import org.http4k.fanbelt.store.Cursor
import org.http4k.fanbelt.store.Identified
import org.http4k.fanbelt.store.Rows
import org.http4k.fanbelt.store.Table
import org.http4k.fanbelt.tenancy.TenantId

data class JobRow(override val id: Topic, val named: Int = 1) : Identified<Topic>

/**
 * The job keys every tenant still owes. Each row is keyed by its topic placed in its tenant, `@job/tenant/key`, so the topic names the tenant.
 */
internal class JobTables(private val rows: Table<Topic, JobRow>) {
    fun record(tenant: TenantId, topics: Set<Topic>) = topics
        .filterIsInstance<JobTopic>()
        .map(tenant::invoke)
        .forEach { placed ->
            when {
                rows.get(placed) == null -> rows.insert(JobRow(placed))
                else -> rows.update(placed) { it.copy(named = it.named + 1) }
            }
        }

    fun named(placed: Topic) = rows.get(placed)?.named

    fun done(placed: Topic, named: Int): Boolean {
        val row = rows.get(placed) ?: return true
        if (row.named != named) return false
        rows.delete(placed)
        return true
    }

    fun recorded(after: Cursor?): Rows<Topic> = rows.page(after = after, limit = RECOVERY_PAGE).let { Rows(it.items.map(JobRow::id), it.next) }
}

private const val RECOVERY_PAGE = 100
