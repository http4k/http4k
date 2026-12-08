package org.http4k.fanbelt.store.postgres

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.containsSubstring
import org.http4k.fanbelt.store.TableName
import org.http4k.fanbelt.store.reference
import org.http4k.fanbelt.store.sqlBlock
import org.junit.jupiter.api.Disabled
import org.junit.jupiter.api.Test

@Disabled("move to the www repo")
class PostgresSchemaDocsTest {
    @Test
    fun `the reference shows every table Postgres needs, as the schema writes it`() {
        val schema = sqlBlock(
            "fanbelt_tenants, the tenants" to PostgresSchema.tenants(),
            "A document table, one for each TableName: here `orders`" to PostgresSchema.documents(TableName.of("orders")),
            "fanbelt_jobs, if the app runs jobs" to PostgresSchema.jobs(),
            "fanbelt_presence, if presence is kept in Postgres" to PostgresSchema.presence(),
        )

        assertThat(reference(), containsSubstring(schema))
    }
}
