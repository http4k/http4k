package todo

import org.postgresql.ds.PGSimpleDataSource
import org.testcontainers.postgresql.PostgreSQLContainer
import todo.store.TodoSchema
import java.util.concurrent.atomic.AtomicInteger
import javax.sql.DataSource

private val postgres by lazy {
    PostgreSQLContainer("postgres:17-alpine")
        .withEnv("POSTGRES_HOST_AUTH_METHOD", "trust")
        .apply { start() }
}

private val created = AtomicInteger()

/**
 * A new, migrated database of its own, so each test starts with no tenants.
 */
fun freshDatabase(): DataSource {
    val name = "todos_${created.incrementAndGet()}"
    postgres.createConnection("").use { connection -> connection.createStatement().use { it.execute("CREATE DATABASE $name") } }
    return PGSimpleDataSource()
        .apply { setURL("jdbc:postgresql://${postgres.host}:${postgres.firstMappedPort}/$name?user=${postgres.username}") }
        .also(TodoSchema::migrate)
}

