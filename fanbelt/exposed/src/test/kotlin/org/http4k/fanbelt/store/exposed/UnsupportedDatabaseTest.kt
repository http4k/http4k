package org.http4k.fanbelt.store.exposed

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.throws
import org.http4k.fanbelt.store.postgres.PostgresDatabase
import org.http4k.format.Moshi
import org.jetbrains.exposed.v1.jdbc.Database
import org.junit.jupiter.api.Test

class UnsupportedDatabaseTest {
    @Test
    fun `storage refuses a database it has no expressions for`() {
        val h2 = Database.connect("jdbc:h2:mem:unsupported")

        assertThat({ ExposedDocumentStorage(h2, Moshi, PostgresDatabase()) }, throws<IllegalArgumentException>())
    }
}
