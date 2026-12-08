package org.http4k.fanbelt.infrastructure

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import com.natpryce.hamkrest.greaterThanOrEqualTo
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import java.time.Duration
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit.SECONDS
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

class VirtualThreadSchedulerTest {
    private val scheduler = VirtualThreadScheduler()

    @AfterEach
    fun close() = scheduler.close()

    @Test
    fun `a scheduled task runs once its delay has passed`() {
        val ran = CountDownLatch(1)
        val took = AtomicLong()
        val start = System.nanoTime()

        scheduler.schedule(Duration.ofMillis(50)) {
            took.set(System.nanoTime() - start)
            ran.countDown()
        }

        assertThat(ran.await(5, SECONDS), equalTo(true))
        assertThat(Duration.ofNanos(took.get()), greaterThanOrEqualTo(Duration.ofMillis(50)))
    }

    @Test
    fun `a cancelled task never runs, and is let go at once, not held until it would have run`() {
        val ran = AtomicBoolean(false)

        repeat(1000) { scheduler.schedule(Duration.ofDays(7)) { ran.set(true) }.close() }

        assertThat((scheduler as VirtualThreads).waiting, equalTo(0))
        assertThat(ran.get(), equalTo(false))
    }

    @Test
    fun `a repeating task runs until it is closed`() {
        val runs = AtomicInteger()
        val three = CountDownLatch(3)
        val repeating = scheduler.every(Duration.ofMillis(5)) {
            runs.incrementAndGet()
            three.countDown()
        }
        assertThat(three.await(5, SECONDS), equalTo(true))

        repeating.close()
        val closedAt = runs.get()
        Thread.sleep(100)

        assertThat(runs.get(), equalTo(closedAt))
    }

    @Test
    fun `a repeating task waits for its run to end, so a slow run never overlaps the next`() {
        val running = AtomicInteger()
        val most = AtomicInteger()
        val three = CountDownLatch(3)

        val repeating = scheduler.every(Duration.ofMillis(1)) {
            most.accumulateAndGet(running.incrementAndGet(), ::maxOf)
            Thread.sleep(20)
            running.decrementAndGet()
            three.countDown()
        }
        assertThat(three.await(5, SECONDS), equalTo(true))
        repeating.close()

        assertThat(most.get(), equalTo(1))
    }

    @Test
    fun `a task still runs while a thousand others are blocked, so a heartbeat isn't starved by stuck redraws or writes`() {
        val released = CountDownLatch(1)
        repeat(1000) { scheduler.execute { released.await() } }

        val ran = CountDownLatch(1)
        scheduler.schedule(Duration.ofMillis(10)) { ran.countDown() }

        assertThat(ran.await(5, SECONDS), equalTo(true))
        released.countDown()
    }
}
