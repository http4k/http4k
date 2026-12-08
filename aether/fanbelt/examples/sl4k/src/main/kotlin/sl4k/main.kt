package sl4k

import io.lettuce.core.RedisClient
import org.http4k.config.Environment.Companion.ENV
import org.http4k.config.EnvironmentKey
import org.http4k.fanbelt.bus.redis.RedisTransport
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.presence.redis.RedisPresenceBackend
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.lens.uri
import org.http4k.server.Jetty
import sl4k.domain.ChannelName
import sl4k.domain.GENERAL
import sl4k.web.foundTeam

val REDIS_URL = EnvironmentKey.uri().required("REDIS_URL")

fun main(args: Array<String>) {
    val redis = RedisClient.create(REDIS_URL(ENV).toString())
    val app = App(AppRuntime()) { AppInfra(it, RedisTransport(redis), RedisPresenceBackend(redis), ENV) }
    val server = app.asServer(Jetty(args.firstOrNull()?.toInt() ?: 9000)).start()
    app.handler.http!!(foundTeam(TenantId.of("demo"), GENERAL, ChannelName.of("random")))
    Runtime.getRuntime().addShutdownHook(Thread { server.stop(); redis.shutdown() })
    println("sl4k on http://localhost:${server.port()}/teams/demo/")
}
