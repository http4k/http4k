package org.http4k.fanbelt.store.exposed

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.fanbelt.job.Jobs
import org.http4k.fanbelt.presence.exposed.PresenceTable
import org.http4k.fanbelt.store.Tenants
import org.http4k.fanbelt.store.notes
import org.http4k.fanbelt.store.postgres.PostgresDocumentSql
import org.http4k.fanbelt.store.postgres.postgresUrl
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.migration.jdbc.MigrationUtils
import org.junit.jupiter.api.Test

class PostgresSchemaTest {
    @Test
    fun `Exposed finds nothing to change in tables made from the Postgres schema`() {
        val tables = listOf(DocumentDialect(PostgresDocumentSql).schema(notes), DocumentDialect(PostgresDocumentSql).schema(Jobs.TABLE), DocumentDialect(PostgresDocumentSql).schema(Tenants.TABLE), PresenceTable())

        val changes = transaction(Database.connect(postgresUrl)) { MigrationUtils.statementsRequiredForDatabaseMigration(*tables.toTypedArray()) }

        assertThat(changes, equalTo(emptyList()))
    }
}
