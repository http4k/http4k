package org.http4k.fanbelt.store.postgres

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import com.natpryce.hamkrest.sameInstance
import dev.forkhandles.tx.RetryPolicy
import org.http4k.fanbelt.store.SqlDatabase
import org.junit.jupiter.api.Test
import java.time.Duration

class PostgresDatabaseTest {
    @Test
    fun `a refused transaction runs again as the database's retry policy allows`() {
        val threeAttempts: RetryPolicy = { attempt -> Duration.ofMillis(attempt.toLong()).takeIf { attempt < 3 } }

        assertThat((1..3).map(PostgresDatabase(retryPolicy = threeAttempts).retryPolicy), equalTo(listOf(Duration.ofMillis(1), Duration.ofMillis(2), null)))
    }

    @Test
    fun `by default, a refused transaction runs again as SQL storage's default allows`() {
        assertThat(PostgresDatabase().retryPolicy, sameInstance(SqlDatabase.RETRY))
    }
}
