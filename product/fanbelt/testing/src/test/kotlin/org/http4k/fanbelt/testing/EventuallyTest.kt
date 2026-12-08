package org.http4k.fanbelt.testing

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import com.natpryce.hamkrest.throws
import org.junit.jupiter.api.Test
import java.time.Duration.ofMillis
import java.time.Duration.ofSeconds
import java.util.concurrent.atomic.AtomicInteger

class EventuallyTest {
    private fun <T> quickly(check: () -> T) = eventually(within = ofSeconds(5), interval = ofMillis(1), check = check)

    @Test
    fun `an assertion that doesn't hold yet is worth waiting for`() {
        val reads = AtomicInteger()

        quickly { assertThat(reads.incrementAndGet(), equalTo(3)) }

        assertThat(reads.get(), equalTo(3))
    }

    @Test
    fun `any exception is worth waiting for, and the value it finally gives is returned`() {
        val reads = AtomicInteger()

        val found = quickly { List(reads.getAndIncrement()) { "row" }.single() }

        assertThat(found to reads.get(), equalTo("row" to 2))
    }

    @Test
    fun `it gives up in the end`() {
        assertThat({ eventually(within = ofMillis(20), interval = ofMillis(1)) { emptyList<String>().single() } }, throws<NoSuchElementException>())
    }
}
