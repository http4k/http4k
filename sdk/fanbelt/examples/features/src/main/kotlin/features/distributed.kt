package features

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import io.lettuce.core.RedisClient
import org.http4k.config.Environment.Companion.ENV
import org.http4k.core.Uri
import org.http4k.fanbelt.bus.redis.RedisTransport
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.presence.redis.RedisPresenceBackend
import org.http4k.fanbelt.store.exposed.ExposedBackend
import org.http4k.fanbelt.store.postgres.PostgresDatabase
import org.http4k.fanbelt.store.postgres.PostgresSchema
import org.http4k.fanbelt.tenancy.PlainTenancy
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.fanbelt.tenancy.invoke
import org.http4k.server.Jetty
import org.http4k.server.uri

private const val POSTGRES_URL = "jdbc:postgresql://localhost:5432/postgres?user=postgres&password=secret"

private const val REDIS_URL = "redis://localhost:6379"

fun main() {
    val runtime = AppRuntime()
    val redis = RedisClient.create(REDIS_URL)
    val statusService = StandInStatusService().start()
    val dataSource = dataSource()
    val storage = { runtime: AppRuntime -> ExposedBackend(dataSource, PostgresDatabase(), runtime.events).storage(FeaturesJson) }
    val infra = AppInfra(runtime, RedisTransport(redis), RedisPresenceBackend(redis), ENV, storage)
    val server = App(runtime, { infra }, statusService = statusService.uri()).asServer(Jetty(0)).start()
    PlainTenancy.create(infra, TenantId.of("demo"))
    val ci = StandInCi(Uri.of("http://localhost:${server.port()}/spaces/demo/"))
    Runtime.getRuntime().addShutdownHook(Thread { ci.close(); server.stop(); statusService.stop(); redis.shutdown() })
    println("Fanbelt features on http://localhost:${server.port()}, over Postgres and Redis")
}

private fun dataSource() = HikariDataSource(HikariConfig().apply { jdbcUrl = POSTGRES_URL }).apply {
    connection.use { connection -> connection.createStatement().use { statement -> (PostgresSchema.tenants() + SPACE_TABLES.flatMap(PostgresSchema::documents) + PostgresSchema.jobs()).forEach(statement::execute) } }
}
