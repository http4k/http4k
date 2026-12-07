package boxoffice

import boxoffice.domain.Actor
import boxoffice.domain.Layout
import boxoffice.domain.Opening
import boxoffice.domain.ShowTitle
import boxoffice.fakes.FakePaymentProvider
import boxoffice.feature.BoxOfficeFeature
import boxoffice.feature.Theatres
import org.http4k.client.JavaHttpClient
import org.http4k.core.Uri
import org.http4k.core.then
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.filter.ClientFilters.SetBaseUriFrom
import org.http4k.server.Jetty
import org.http4k.server.asServer

private val seedData = Opening(
    mapOf(
        ShowTitle.of("Midnight Owls") to Layout(rows = 8, seatsPerRow = 12),
        ShowTitle.of("The Lantern Choir") to Layout(rows = 5, seatsPerRow = 10)
    )
)

fun main() {
    val payments = FakePaymentProvider().asServer(Jetty(9200)).start()
    val runtime = AppRuntime(http = SetBaseUriFrom(Uri.of("http://localhost:${payments.port()}")).then(JavaHttpClient()))
    val demo = TenantId.of("demo")
    val infra = AppInfra(runtime)
    val server = App(runtime) { infra }.asServer(Jetty(9000)).start()
    Theatres(infra, BoxOfficeFeature(runtime.clock, runtime.random))
        .open(demo, Actor.System, seedData)
    Runtime.getRuntime().addShutdownHook(Thread { server.stop(); payments.stop() })
    println("Fanbelt box office on http://localhost:${server.port()}/theatres/demo/")
}
