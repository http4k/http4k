package org.http4k.fanbelt.tenancy

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.core.Method.GET
import org.http4k.core.Method.POST
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.NOT_FOUND
import org.http4k.core.Status.Companion.OK
import org.http4k.core.Uri
import org.http4k.fanbelt.feature.Changes
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.testing.infrastructure.TestScheduler
import org.http4k.routing.bind
import org.http4k.routing.poly
import org.http4k.routing.routes
import org.http4k.routing.sse
import org.http4k.routing.sse.bind
import org.junit.jupiter.api.Test

class WorkspaceTest {
    private val infra = AppInfra(AppRuntime(scheduler = TestScheduler())).apply { start() }
        .apply { PlainTenancy.create(this, TenantId.of("acme")) }

    private val workspace = Workspace(infra, "/lists/{list}")

    private val app = workspace.routes(
        poly(
            routes(
                "/" bind GET to { request -> Response(OK).body(workspace.scope(request).tenant.value) },
                "/home" bind GET to { request -> Response(OK).body(workspace.uri(request).toString()) },
                "/todos" bind POST to { Response(OK) },
            ),
            "/" bind sse { it.close() },
        )
    )

    private val http = app.http!!
    private val stream = app.sse!!

    @Test
    fun `a tenant that was created reaches its routes, with its own scope`() {
        val response = http(Request(GET, "/lists/acme/"))

        assertThat(response.status, equalTo(OK))
        assertThat(response.bodyString(), equalTo("acme"))
        assertThat(http(Request(POST, "/lists/acme/todos")).status, equalTo(OK))
        assertThat(stream(Request(GET, "/lists/acme/")).status, equalTo(OK))
    }

    @Test
    fun `a tenant that was never created is not found, for pages, commands and streams`() {
        assertThat(http(Request(GET, "/lists/ghost/")).status, equalTo(NOT_FOUND))
        assertThat(http(Request(POST, "/lists/ghost/todos")).status, equalTo(NOT_FOUND))
        assertThat(stream(Request(GET, "/lists/ghost/")).status, equalTo(NOT_FOUND))
    }

    @Test
    fun `a tenant name that doesn't parse is not found`() {
        assertThat(http(Request(GET, "/lists/not%20a%20name/")).status, equalTo(NOT_FOUND))
        assertThat(stream(Request(GET, "/lists/not%20a%20name/")).status, equalTo(NOT_FOUND))
    }

    @Test
    fun `the tenant's root is built from the template`() {
        assertThat(workspace.uri(TenantId.of("acme")), equalTo(Uri.of("/lists/acme/")))
    }

    @Test
    fun `a request's tenant root is built from the template too`() {
        assertThat(http(Request(GET, "/lists/acme/home")).bodyString(), equalTo("/lists/acme/"))
    }

    @Test
    fun `the workspace creates and deletes tenants on its infra, and lists them across every tenant`() {
        val globex = TenantId.of("globex")

        assertThat(workspace.create(PlainTenancy.create, globex) is Changes<*>, equalTo(true))
        assertThat(workspace.directory { it.page().items.map(Tenant::id) }, equalTo(listOf(TenantId.of("acme"), globex)))

        assertThat(workspace.delete(PlainTenancy.delete, globex), equalTo(Changes.of(emptySet(), Unit)))
        assertThat(workspace.directory { it.page().items.map(Tenant::id) }, equalTo(listOf(TenantId.of("acme"))))
    }
}
