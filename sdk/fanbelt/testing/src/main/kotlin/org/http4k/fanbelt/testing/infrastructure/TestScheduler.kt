package org.http4k.fanbelt.testing.infrastructure

import dev.forkhandles.time.DeterministicScheduler
import org.http4k.config.Environment
import org.http4k.fanbelt.infrastructure.FanbeltScheduler
import org.http4k.fanbelt.infrastructure.FanbeltSettings.FANBELT_STREAM_KEEPALIVE
import org.http4k.fanbelt.infrastructure.asFanbeltScheduler
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.concurrent.TimeUnit.MILLISECONDS
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.locks.LockSupport
import kotlin.concurrent.thread

/**
 * A scheduler for tests: work runs, and time moves, only when the test says so.
 */
class TestScheduler private constructor(private val time: DeterministicScheduler) : FanbeltScheduler by time.asFanbeltScheduler() {
    constructor(start: Instant = Instant.EPOCH) : this(DeterministicScheduler(start))

    /**
     * Reads this scheduler's time.
     */
    val clock: Clock = time.toClock()

    /**
     * Moves time on by [by], running the work that comes due.
     */
    fun tick(by: Duration) = time.tick(by)

    /**
     * Runs all the work due now, including the work it starts.
     */
    fun runUntilIdle() = time.runUntilIdle()

    /**
     * Runs work as it arrives, on a thread of its own, for a server a real browser talks to. Close it to stop.
     */
    fun pumping(): AutoCloseable {
        val pumping = AtomicBoolean(true)
        val pump = thread(isDaemon = true, name = "test-scheduler-pump") {
            while (pumping.get()) {
                runUntilIdle()
                LockSupport.parkNanos(MILLISECONDS.toNanos(1))
            }
        }
        return AutoCloseable {
            pumping.set(false)
            pump.join()
        }
    }

    /**
     * Moves time past a few keep-alives, so the server notices browser tabs that have closed.
     */
    fun noticeClosedTabs() = repeat(3) {
        Thread.sleep(20)
        tick(FANBELT_STREAM_KEEPALIVE(Environment.EMPTY))
    }

    override fun close() {}
}
