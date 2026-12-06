package org.http4k.fanbelt.store.exposed

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.throws
import org.h2.jdbcx.JdbcDataSource
import org.http4k.fanbelt.store.postgres.PostgresDatabase
import org.http4k.format.Moshi
import org.junit.jupiter.api.Test

class UnsupportedDatabaseTest {
    @Test
    fun `storage refuses a database it has no expressions for`() {
        val h2 = JdbcDataSource().apply { setURL("jdbc:h2:mem:unsupported") }

        assertThat({ ExposedBackend(h2, PostgresDatabase()).storage(Moshi) }, throws<IllegalArgumentException>())
    }
}
