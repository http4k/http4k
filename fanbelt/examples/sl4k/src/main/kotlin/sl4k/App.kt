package sl4k

import io.opentelemetry.api.GlobalOpenTelemetry
import io.opentelemetry.api.OpenTelemetry
import org.http4k.core.Brotli
import org.http4k.core.ContentEncoding
import org.http4k.core.HttpHandler
import org.http4k.core.Method.GET
import org.http4k.core.Response
import org.http4k.core.Status.Companion.SEE_OTHER
import org.http4k.core.Uri
import org.http4k.core.then
import org.http4k.fanbelt.auth.Authenticated
import org.http4k.fanbelt.events.ReportFailures
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.infrastructure.Node
import org.http4k.fanbelt.job.Jobs
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.fanbelt.tenancy.Workspace
import org.http4k.filter.OpenTelemetryTracing
import org.http4k.filter.PolyFilters
import org.http4k.lens.location
import org.http4k.routing.ResourceLoader
import org.http4k.routing.bind
import org.http4k.routing.poly
import org.http4k.routing.static
import org.http4k.template.HandlebarsTemplates
import sl4k.domain.Viewer
import sl4k.feature.ChatFeature
import sl4k.web.ChatRoutes
import sl4k.web.EnsureViewer
import sl4k.web.principal
import sl4k.web.viewerId

fun App(
    runtime: AppRuntime = AppRuntime(),
    openTelemetry: OpenTelemetry = GlobalOpenTelemetry.get(),
    infrastructure: (AppRuntime) -> AppInfra = ::AppInfra,
): Sl4k {
    val runtime = runtime.traced(openTelemetry)
    val infra = infrastructure(runtime)
    val chat = ChatFeature(runtime)
    val workspace = Workspace(infra, "/teams/{team}")
    val renderer = HandlebarsTemplates().CachingClasspath()
    val jobs = Jobs(infra, chat.unfurling.unfurl)
    val oneTeam = ChatRoutes(chat, workspace, renderer, chat.unfurling.sites)

    val home = poly(
        "/public" bind static(ResourceLoader.Classpath("public")),
        EnsureViewer(runtime.random).then("/" bind GET to { Response(SEE_OTHER).location(workspace.uri(TenantId.of("demo"))) }),
    )

    val app = PolyFilters.OpenTelemetryTracing(openTelemetry)
        .then(PolyFilters.Compression(ContentEncoding.Brotli()))
        .then(PolyFilters.ReportTransaction(runtime.events))
        .then(ReportFailures(runtime.events))
        .then(poly(home, workspace.routes(Authenticated(principal, refused) { it.viewerId()?.let(::Viewer) }.then(oneTeam))))

    return Sl4k(Node(app, runtime, infra, jobs), infra)
}

/**
 * A running sl4k: its node, and the infra it built, for creating teams.
 */
class Sl4k(val node: Node, val infra: AppInfra)

private val refused: HttpHandler = { Response(SEE_OTHER).location(Uri.of("/")) }
