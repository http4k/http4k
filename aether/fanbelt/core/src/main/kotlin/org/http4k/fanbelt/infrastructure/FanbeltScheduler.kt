package org.http4k.fanbelt.infrastructure

import org.http4k.fanbelt.bus.Subscription
import java.time.Duration
import java.util.concurrent.Executor
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit.NANOSECONDS

/**
 * Runs an app's work: now, once a delay has passed, or again and again. Closing what [schedule] or [every] returns stops it.
 */
interface FanbeltScheduler : Executor, AutoCloseable {
    fun schedule(delay: Duration, task: () -> Unit): Subscription

    /**
     * Runs [task] each time [interval] passes after the run before it ends, so a slow run never overlaps the next.
     */
    fun every(interval: Duration, task: () -> Unit): Subscription
}

/**
 * This executor as a [FanbeltScheduler], so an app or a test can run on it.
 */
fun ScheduledExecutorService.asFanbeltScheduler(): FanbeltScheduler = object : FanbeltScheduler {
    private val executor = this@asFanbeltScheduler

    override fun execute(task: Runnable) = executor.execute(task)

    override fun schedule(delay: Duration, task: () -> Unit) =
        executor.schedule(task, delay.toNanos(), NANOSECONDS).let { Subscription { it.cancel(false) } }

    override fun every(interval: Duration, task: () -> Unit) =
        executor.scheduleWithFixedDelay(task, interval.toNanos(), interval.toNanos(), NANOSECONDS).let { Subscription { it.cancel(false) } }

    override fun close() = executor.close()
}
