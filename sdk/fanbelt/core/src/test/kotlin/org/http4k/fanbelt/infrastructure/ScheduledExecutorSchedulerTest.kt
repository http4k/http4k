package org.http4k.fanbelt.infrastructure

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import dev.forkhandles.time.DeterministicScheduler
import org.junit.jupiter.api.Test
import java.time.Duration.ofSeconds
import java.time.Instant
import java.util.concurrent.CopyOnWriteArrayList

class ScheduledExecutorSchedulerTest {
    private val time = DeterministicScheduler(Instant.EPOCH)
    private val scheduler = time.asFanbeltScheduler()
    private val ran = CopyOnWriteArrayList<String>()

    @Test
    fun `an executor's scheduler runs now, after a delay and repeatedly, on the executor's time`() {
        scheduler.execute { ran += "now" }
        scheduler.schedule(ofSeconds(5)) { ran += "later" }
        scheduler.every(ofSeconds(2)) { ran += "again" }

        time.tick(ofSeconds(5))

        assertThat(ran.groupingBy { it }.eachCount(), equalTo(mapOf("now" to 1, "again" to 2, "later" to 1)))
    }

    @Test
    fun `a closed task on an executor's scheduler never runs`() {
        scheduler.schedule(ofSeconds(5)) { ran += "later" }.close()
        scheduler.every(ofSeconds(2)) { ran += "again" }.close()

        time.tick(ofSeconds(5))

        assertThat(ran.toList(), equalTo(emptyList()))
    }
}
