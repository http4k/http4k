package todo.store

import org.http4k.fanbelt.store.postgres.PostgresSchema
import javax.sql.DataSource

/**
 * The app's migration: Fanbelt's tenants table, and the app's own todos table, each todo a row that goes with its tenant.
 */
object TodoSchema {
    val statements = PostgresSchema.tenants() + listOf(
        "CREATE TABLE IF NOT EXISTS todos (tenant VARCHAR(100) NOT NULL REFERENCES fanbelt_tenants (tenant) ON DELETE CASCADE, id UUID NOT NULL, seq BIGSERIAL NOT NULL, title VARCHAR(200) NOT NULL, done BOOLEAN NOT NULL, PRIMARY KEY (tenant, id))",
        "CREATE INDEX IF NOT EXISTS todos_tenant_seq ON todos (tenant, seq)",
    )

    fun migrate(dataSource: DataSource) = dataSource.connection.use { connection ->
        connection.createStatement().use { statement -> statements.forEach(statement::execute) }
    }
}
