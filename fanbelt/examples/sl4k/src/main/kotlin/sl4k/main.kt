package sl4k

import io.lettuce.core.RedisClient
import io.opentelemetry.api.GlobalOpenTelemetry
import org.http4k.config.Environment.Companion.ENV
import org.http4k.config.EnvironmentKey
import org.http4k.fanbelt.bus.redis.RedisTransport
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.presence.redis.RedisPresenceBackend
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.fanbelt.tenancy.invoke
import org.http4k.lens.uri
import org.http4k.server.Jetty
import sl4k.domain.ChannelName
import sl4k.domain.Founding
import sl4k.domain.GENERAL
import sl4k.feature.Teams

val REDIS_URL = EnvironmentKey.uri().required("REDIS_URL")

fun main(args: Array<String>) {
    val openTelemetry = GlobalOpenTelemetry.get()
    val runtime = AppRuntime().traced(openTelemetry)
    val redis = RedisClient.create(REDIS_URL(ENV).toString())
    val infra = AppInfra(runtime, RedisTransport(redis), RedisPresenceBackend(redis), ENV)
    val server = App(runtime, openTelemetry) { infra }.asServer(Jetty(args.firstOrNull()?.toInt() ?: 9000)).start()
    val demo = TenantId.of("demo")
    Teams(runtime).create(infra, demo, Founding(listOf(GENERAL, ChannelName.of("random"))))
    Runtime.getRuntime().addShutdownHook(Thread { server.stop(); redis.shutdown() })
    println("sl4k on http://localhost:${server.port()}/teams/demo/")
}
