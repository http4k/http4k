package org.http4k.fanbelt.testing.example

import org.http4k.core.Method.GET
import org.http4k.core.Method.POST
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.OK
import org.http4k.core.Uri
import org.http4k.core.cookie.Cookie
import org.http4k.fanbelt.feature.invoke
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.infrastructure.Node
import org.http4k.fanbelt.input.GoTo
import org.http4k.fanbelt.page.Layout
import org.http4k.fanbelt.page.Page
import org.http4k.fanbelt.page.PageShell
import org.http4k.fanbelt.page.Region
import org.http4k.fanbelt.page.Viewing
import org.http4k.fanbelt.page.bind
import org.http4k.fanbelt.tenancy.Workspace
import org.http4k.fanbelt.tenancy.execute
import org.http4k.fanbelt.tenancy.read
import org.http4k.lens.Cookies
import org.http4k.routing.bind
import org.http4k.routing.poly
import org.http4k.routing.routes
import org.http4k.template.TemplateRenderer
import org.http4k.template.ViewModel

fun GreetingApp(runtime: AppRuntime = AppRuntime(), infrastructure: (AppRuntime) -> AppInfra = ::AppInfra): Node {
    val infra = infrastructure(runtime)
    val workspace = Workspace(infra, "/{board}")

    val greeting = Region("greeting", renderer, GreetingFeature.greeting) { greeting, who: PersonName -> GreetingView(greeting, who) }
    val watching = Region("watching", renderer, GreetingFeature.watching) { present -> WatchingView(present.keys.map { it.value }.sorted()) }
    val page = Page(
        workspace,
        Layout(listOf(greeting, watching), renderer, signals = GreetingSignals()) { shell -> GreetingPageView(shell) },
        Viewing(person, GreetingFeature.arrive { it.actor }),
    )

    val actions = routes(
        "/say" bind POST to workspace.execute(GreetingFeature.say, person, reset = setOf(GreetingSignals::text)) { signals: GreetingSignals -> signals.text },
        "/clear" bind POST to workspace.execute(GreetingFeature.clear, person) { },
        "/share" bind POST to workspace.execute(GreetingFeature.share, person, feedback = GoTo { Uri.of("shared") }) { _: GreetingSignals -> },
        "/shared" bind GET to workspace.read(GreetingFeature.shareable, person) { greeting -> Response(OK).body(shared(greeting)) },
    )

    return Node(workspace.routes(poly(listOf(actions), "/" bind page)), runtime, infra)
}

fun personCookie(name: PersonName) = Cookie("person", name.value, path = "/")

private val personLens = Cookies.required("person")

private val person = { request: Request -> PersonName.of(personLens(request).value) }

data class GreetingSignals(val text: String = "")

data class GreetingView(val greeting: Greeting?, val viewer: PersonName) : ViewModel

data class GreetingPageView(val shell: PageShell) : ViewModel

data class WatchingView(val names: List<String>) : ViewModel

private val renderer: TemplateRenderer = { model ->
    when (model) {
        is GreetingPageView -> page(model.shell)
        is GreetingView -> greeting(model)
        is WatchingView -> watching(model)
        else -> error("no template for $model")
    }
}

private fun page(shell: PageShell) = $$"""<!doctype html>
<html>
<head>
  <base href="$${shell.base}">
  <script type="module" src="https://cdn.jsdelivr.net/gh/starfederation/datastar@v1.0.4/bundles/datastar.js"></script>
</head>
<body data-init="$${shell.connect.escaped()}" data-signals="$${shell.signals.escaped()}">
  <form data-on:submit="@post('say')">
    <input class="text" data-bind:text aria-label="Greeting">
    <p class="error" data-show="$errors.text" data-text="$errors.text"></p>
  </form>
  <button class="share" data-on:click="@post('share')">Share</button>
  $${shell.regions.getValue("greeting")}
  $${shell.regions.getValue("watching")}
</body>
</html>"""

private fun greeting(view: GreetingView) = when (val greeting = view.greeting) {
    null -> """<div id="greeting"></div>"""
    else -> """<div id="greeting"><p class="text">${greeting.text.escaped()}</p>${clearButton(greeting, view.viewer)}</div>"""
}

private fun watching(view: WatchingView) = """<div id="watching">${view.names.joinToString("") { "<span>${it.escaped()}</span>" }}</div>"""

private fun shared(greeting: Greeting) = """<!doctype html><html><body><p class="shared">${greeting.text.escaped()}</p></body></html>"""

private fun clearButton(greeting: Greeting, viewer: PersonName) =
    if (greeting.by == viewer) """<button class="clear" data-on:click="@post('clear')">Clear</button>""" else ""

private fun String.escaped() = replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
