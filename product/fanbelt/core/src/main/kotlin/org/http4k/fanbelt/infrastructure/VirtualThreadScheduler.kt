package org.http4k.fanbelt.infrastructure

import org.http4k.fanbelt.bus.Subscription
import java.time.Duration
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit.NANOSECONDS
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * The default scheduler: one thread keeps time, and each task runs on a virtual thread of its own, so a task that blocks holds no thread another needs.
 */
fun VirtualThreadScheduler(): FanbeltScheduler = VirtualThreads()

internal class VirtualThreads : FanbeltScheduler {
    private val timer = ScheduledThreadPoolExecutor(1, Thread.ofPlatform().daemon().name("fanbelt-timer").factory()).apply {
        removeOnCancelPolicy = true
        executeExistingDelayedTasksAfterShutdownPolicy = false
    }
    private val running = Executors.newVirtualThreadPerTaskExecutor()

    val waiting get() = timer.queue.size

    override fun execute(task: Runnable) = running.execute(task)

    override fun schedule(delay: Duration, task: () -> Unit): Subscription {
        val due = timer.schedule({ running.execute(task) }, delay.toNanos(), NANOSECONDS)
        return Subscription { due.cancel(false) }
    }

    override fun every(interval: Duration, task: () -> Unit): Subscription {
        val stopped = AtomicBoolean(false)
        val next = AtomicReference<Subscription>()
        fun again() {
            if (stopped.get()) return
            next.set(
                schedule(interval) {
                    task()
                    again()
                }
            )
            if (stopped.get()) next.get().close()
        }
        again()
        return Subscription {
            stopped.set(true)
            next.get()?.close()
        }
    }

    override fun close() {
        timer.shutdownNow()
        running.close()
    }
}
