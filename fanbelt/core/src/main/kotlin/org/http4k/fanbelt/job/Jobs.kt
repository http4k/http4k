package org.http4k.fanbelt.job

import io.opentelemetry.api.trace.StatusCode.ERROR
import io.opentelemetry.api.trace.StatusCode.OK
import io.opentelemetry.context.Context
import org.http4k.fanbelt.bus.SubscriberFailed
import org.http4k.fanbelt.bus.Subscription
import org.http4k.fanbelt.bus.Topic
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.Lifecycle
import org.http4k.fanbelt.infrastructure.at
import org.http4k.fanbelt.store.TableName
import org.http4k.fanbelt.store.Tenants
import org.http4k.fanbelt.tenancy.TenantId
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Runs the jobs it is given on this node.
 */
class Jobs(private val infra: AppInfra, vararg jobs: Job<*>) : Lifecycle {
    private val jobs = jobs.toList().also { jobs ->
        val shared = jobs.groupBy { it.name }.filterValues { it.size > 1 }.keys
        require(shared.isEmpty()) { "Jobs share a name, so would run each other's work: ${shared.joinToString()}" }
    }.associateBy { it.name.value }
    private val scanning = AtomicBoolean(false)
    private val pending = ConcurrentHashMap.newKeySet<String>()
    private var listening = emptyList<Subscription>()

    @Volatile
    private var closed = false

    companion object {
        val TABLE = TableName.of("fanbelt_jobs")
    }

    override fun start() {
        listening = jobs.keys.map { name -> infra.bus.listen(JobTopic.interest(name), ::heard, ::scan) }
        wakeRecorded()
    }

    override fun close() {
        closed = true
        listening.forEach(Subscription::close)
    }

    private fun heard(placed: Topic) = wake(placed)

    private fun scan() {
        if (scanning.compareAndSet(false, true)) reporting(::rescan)
    }

    private fun rescan() {
        scanning.set(false)
        wakeRecorded()
    }

    private fun reporting(block: () -> Unit) =
        infra.runtime.scheduler.execute { runCatching(block).onFailure { infra.runtime.events(SubscriberFailed(it)) } }

    private fun wakeRecorded() =
        generateSequence(infra.storage.read { it.jobTables().recorded(null) }) { page -> page.next?.let { next -> infra.storage.read { it.jobTables().recorded(next) } } }
            .forEach { it.items.forEach(::wake) }

    private fun wake(placed: Topic) {
        val (tenant, topic) = JobTopic.placed(placed.value)
        val job = jobs[topic.job] ?: return
        if (!closed && pending.add("$topic/$tenant")) infra.runtime.scheduler.execute { attempt(job, tenant, topic) }
    }

    private fun attempt(job: Job<*>, tenant: TenantId, topic: JobTopic) {
        if (closed) return
        val name = "$topic/$tenant"
        var settled = true
        runCatching { infra.storage.locks(name) { settled = traced(job, tenant, topic) { runUntilDone(job, tenant, topic) } } }
            .onFailure { infra.runtime.events(SubscriberFailed(it)) }
        if (settled) pending.remove(name) else infra.runtime.at(infra.runtime.clock.instant() + RETRY) { attempt(job, tenant, topic) }
    }

    private fun traced(job: Job<*>, tenant: TenantId, topic: JobTopic, attempt: () -> Boolean): Boolean {
        val trace = infra.storage.read { it.jobTables().trace(tenant(topic)) }
        val span = infra.runtime.openTelemetry.getTracer(INSTRUMENTATION_NAME).spanBuilder("job ${job.name}")
            .setParent(trace?.parent() ?: Context.root())
            .setAttribute("fanbelt.tenant", tenant.value)
            .setAttribute("fanbelt.job", job.name.value)
            .setAttribute("fanbelt.topic", topic.value)
            .startSpan()
        return try {
            span.makeCurrent().use { attempt() }.also { settled -> span.setStatus(if (settled) OK else ERROR) }
        } catch (failure: Throwable) {
            span.recordException(failure).setStatus(ERROR)
            throw failure
        } finally {
            span.end()
        }
    }

    private fun runUntilDone(job: Job<*>, tenant: TenantId, topic: JobTopic): Boolean {
        while (!closed) {
            val named = infra.storage.read { it.jobTables().named(tenant(topic)) } ?: return true
            if (!job.runIn(infra.scope(tenant), topic)) return false
            if (infra.storage.write { it.jobTables().done(tenant(topic), named) }) return true
        }
        return true
    }
}

private val RETRY = Duration.ofSeconds(1)

private const val INSTRUMENTATION_NAME = "org.http4k.fanbelt"

private fun Tenants.jobTables() = JobTables(globalTables().jobs())
