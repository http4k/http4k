package org.http4k.fanbelt.store.mysql

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.containsSubstring
import org.http4k.fanbelt.store.TableName
import org.http4k.fanbelt.store.reference
import org.http4k.fanbelt.store.sqlBlock
import org.junit.jupiter.api.Disabled
import org.junit.jupiter.api.Test

@Disabled("move to the www repo")
class MySqlSchemaDocsTest {
    @Test
    fun `the reference shows every table MySQL needs, as the schema writes it`() {
        val schema = sqlBlock(
            "fanbelt_tenants, the tenants" to MySqlSchema.tenants(),
            "A document table, one for each TableName: here `orders`" to MySqlSchema.documents(TableName.of("orders")),
            "fanbelt_jobs, if the app runs jobs" to MySqlSchema.jobs(),
            "fanbelt_presence, if presence is kept in MySQL" to MySqlSchema.presence(),
            "fanbelt_locks, which queues each tenant's writes" to MySqlSchema.locks(),
        )

        assertThat(reference(), containsSubstring(schema))
    }
}
