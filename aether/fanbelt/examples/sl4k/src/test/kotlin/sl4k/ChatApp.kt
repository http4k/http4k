package sl4k

import io.opentelemetry.api.OpenTelemetry
import org.http4k.core.HttpHandler
import org.http4k.core.Method.GET
import org.http4k.core.Method.POST
import org.http4k.core.Request
import org.http4k.core.cookie.Cookie
import org.http4k.core.cookie.cookie
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.fanbelt.testing.TestTenant
import org.http4k.fanbelt.testing.infrastructure.TestScheduler
import org.http4k.testing.RecordingEvents
import org.http4k.testing.toHttpHandler
import sl4k.domain.ChannelName
import sl4k.domain.Founding
import sl4k.domain.MessageText
import sl4k.feature.Teams
import sl4k.store.ChatTables
import java.util.Random

private val acme = TenantId.of("acme")

fun datastarPost(path: String, cookie: Cookie, body: String) =
    Request(POST, "/teams/acme/$path").header("datastar-request", "true").header("content-type", "application/json").cookie(cookie).body(body)

fun <R> TestTenant.chat(block: (ChatTables) -> R) = tables { block(ChatTables(it)) }

fun TestTenant.messageNamed(text: MessageText) = chat { tables -> tables.messages.page().items.first { it.text == text } }

fun TestTenant.attachmentNamed(name: String) = chat { tables -> tables.attachments.page().items.firstOrNull { it.name.value == name } }

fun TestTenant.bookmarkNamed(title: String) = chat { tables -> tables.bookmarks.page().items.first { it.title.value == title } }

class ChatApp(sites: HttpHandler = fakeSites, openTelemetry: OpenTelemetry = OpenTelemetry.noop()) {
    val scheduler = TestScheduler()
    private val recorded = RecordingEvents()
    private val runtime = AppRuntime(
        clock = scheduler.clock,
        random = Random(0),
        events = recorded,
        scheduler = scheduler,
        http = sites,
        openTelemetry = openTelemetry,
    )
    private val infra = AppInfra(runtime)
    val node = App(runtime) { infra }.apply { start() }
    val events get() = recorded.toList()
    val http = node.handler.toHttpHandler()

    val tenant = TestTenant(infra, acme).apply { given(Teams(runtime).create, Founding(listOf(ChannelName.of("general")))) }

    fun post(path: String, cookie: Cookie, body: String) = http(datastarPost(path, cookie, body))

    fun get(path: String, cookie: Cookie) = http(Request(GET, "/teams/acme/$path").cookie(cookie))
}
