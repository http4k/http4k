package features

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import features.builds.BuildLog
import features.grid.GridTables
import features.notes.Noticeboard
import features.rooms.Rooms
import io.lettuce.core.RedisClient
import org.http4k.config.Environment.Companion.ENV
import org.http4k.core.Uri
import org.http4k.fanbelt.bus.redis.RedisTransport
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.presence.redis.RedisPresenceBackend
import org.http4k.fanbelt.store.TableName
import org.http4k.fanbelt.store.exposed.ExposedBackend
import org.http4k.fanbelt.store.postgres.PostgresDatabase
import org.http4k.fanbelt.store.postgres.PostgresSchema
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.server.Jetty
import org.http4k.server.uri

private const val POSTGRES_URL = "jdbc:postgresql://localhost:5432/postgres?user=postgres&password=secret"

private const val REDIS_URL = "redis://localhost:6379"

fun main() {
    val runtime = AppRuntime()
    val redis = RedisClient.create(REDIS_URL)
    val statusService = StandInStatusService().start()
    val server = App(runtime, { runtime ->
        AppInfra(runtime, RedisTransport(redis), RedisPresenceBackend(redis), ENV) {
            ExposedBackend(dataSource(), PostgresDatabase(), it.events).storage(FeaturesJson)
                .also { storage -> Spaces(storage).create(TenantId.of("demo"), SpaceDetails(runtime.clock.instant())) }
        }
    }, statusService = statusService.uri()).asServer(Jetty(0)).start()
    val ci = StandInCi(Uri.of("http://localhost:${server.port()}/spaces/demo/"))
    Runtime.getRuntime().addShutdownHook(Thread { ci.close(); server.stop(); statusService.stop(); redis.shutdown() })
    println("Fanbelt features on http://localhost:${server.port()}, over Postgres and Redis")
}

private fun dataSource() = HikariDataSource(HikariConfig().apply { jdbcUrl = POSTGRES_URL }).apply {
    val tables = listOf(SpaceTables.SPACES, GridTables.CELLS, BuildLog.BUILDS, Noticeboard.NOTES, Rooms.ROOMS, Rooms.LINES, Rooms.SEEN, TableName.of("fanbelt_jobs"))
    connection.use { connection -> connection.createStatement().use { statement -> tables.flatMap(PostgresSchema::documents).forEach(statement::execute) } }
}
