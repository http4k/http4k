package org.http4k.fanbelt.testing.example

import org.http4k.core.Method.POST
import org.http4k.core.Request
import org.http4k.core.cookie.Cookie
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.infrastructure.Node
import org.http4k.fanbelt.page.Layout
import org.http4k.fanbelt.page.Page
import org.http4k.fanbelt.page.PageShell
import org.http4k.fanbelt.page.Region
import org.http4k.fanbelt.page.Viewing
import org.http4k.fanbelt.page.bind
import org.http4k.fanbelt.store.Identified
import org.http4k.fanbelt.tenancy.Tenancy
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.fanbelt.tenancy.Workspace
import org.http4k.lens.Cookies
import org.http4k.routing.bind
import org.http4k.routing.poly
import org.http4k.routing.routes
import org.http4k.template.TemplateRenderer
import org.http4k.template.ViewModel

fun GreetingApp(runtime: AppRuntime = AppRuntime(), infrastructure: (AppRuntime) -> AppInfra = ::AppInfra): Node {
    val infra = infrastructure(runtime)
    val workspace = Workspace(Boards(infra), "/{board}")

    val greeting = Region("greeting", renderer, GreetingFeature.greeting) { greeting, who: PersonName -> GreetingView(greeting, who) }
    val page = Page(workspace, Layout(listOf(greeting), renderer, signals = GreetingSignals()) { shell -> GreetingPageView(shell) }, Viewing(person))

    val actions = routes(
        "/say" bind POST to workspace.execute(GreetingFeature.say, person, reset = setOf(GreetingSignals::text)) { signals: GreetingSignals -> signals.text },
        "/clear" bind POST to workspace.execute(GreetingFeature.clear, person) { },
    )

    return Node(workspace.routes(poly(listOf(actions), "/" bind page)), runtime, infra)
}

data class Board(override val id: TenantId) : Identified<TenantId>

fun Boards(infra: AppInfra) = Tenancy<Board>(infra, setOf(GREETINGS))

fun personCookie(name: PersonName) = Cookie("person", name.value, path = "/")

private val personLens = Cookies.required("person")

private val person = { request: Request -> PersonName.of(personLens(request).value) }

data class GreetingSignals(val text: String = "")

data class GreetingView(val greeting: Greeting?, val viewer: PersonName) : ViewModel

data class GreetingPageView(val shell: PageShell) : ViewModel

private val renderer: TemplateRenderer = { model ->
    when (model) {
        is GreetingPageView -> page(model.shell)
        is GreetingView -> greeting(model)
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
  $${shell.regions.getValue("greeting")}
</body>
</html>"""

private fun greeting(view: GreetingView) = when (val greeting = view.greeting) {
    null -> """<div id="greeting"></div>"""
    else -> """<div id="greeting"><p class="text">${greeting.text.escaped()}</p>${clearButton(greeting, view.viewer)}</div>"""
}

private fun clearButton(greeting: Greeting, viewer: PersonName) =
    if (greeting.by == viewer) """<button class="clear" data-on:click="@post('clear')">Clear</button>""" else ""

private fun String.escaped() = replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
