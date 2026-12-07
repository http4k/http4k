package org.http4k.fanbelt.page

import com.natpryce.hamkrest.anyElement
import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.containsSubstring
import com.natpryce.hamkrest.equalTo
import com.natpryce.hamkrest.isEmpty
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Uri
import org.http4k.fanbelt.Company
import org.http4k.fanbelt.acme
import org.http4k.fanbelt.companies
import org.http4k.fanbelt.connect
import org.http4k.fanbelt.feature.Access
import org.http4k.fanbelt.feature.ActorKey
import org.http4k.fanbelt.feature.Allowed
import org.http4k.fanbelt.feature.Changes
import org.http4k.fanbelt.feature.Operation
import org.http4k.fanbelt.feature.OperationName
import org.http4k.fanbelt.feature.Rejected
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.input.FieldName
import org.http4k.fanbelt.state.DerivedState
import org.http4k.fanbelt.store.record
import org.http4k.fanbelt.tenancy.Tenancy
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.fanbelt.tenancy.Workspace
import org.http4k.fanbelt.tenancy.delete
import org.http4k.fanbelt.testing.infrastructure.TestScheduler
import org.http4k.template.ViewModel
import org.junit.jupiter.api.Test
import java.time.Instant

class DeletedTenantTest {
    private data class Shown(val text: String) : ViewModel

    private val scheduler = TestScheduler(Instant.parse("2026-01-01T00:00:00Z"))
    private val infra = AppInfra(AppRuntime(scheduler = scheduler)).apply { start() }
    private val globex = TenantId.of("globex")
    private val tenancy = companies(infra, acme, globex)
    private val workspace = Workspace(tenancy, "/{company}", { TenantId.of(it.query("company")!!) }, { Uri.of("/") })

    private val board = DerivedState<Unit, String>("board") { _, _ -> "the board" }
    private val layout = Layout(listOf(Region("board", { """<p id="board">${(it as Shown).text}</p>""" }, board) { text -> Shown(text) }), { (it as Shown).text }) { shell ->
        Shown(shell.regions.values.joinToString(""))
    }
    private val page = Page(workspace, layout)
    private val member = DerivedState<ActorKey<String, Unit>, Access<String>>("member") { _, (viewer, _) -> Allowed(viewer) }
    private val toLobby = Page(workspace, layout, Viewing({ request: Request -> request.query("as")!! }, member, { Uri.of("/lobby") }))

    private fun watching(page: Page, tenant: TenantId) = page.connect(Request(GET, "/?company=$tenant&as=sam")).also { scheduler.runUntilIdle() }

    @Test
    fun `deleting a tenant sends its open pages' viewers home and ends their streams`() {
        val stream = watching(page, acme)

        tenancy.delete(acme)
        scheduler.runUntilIdle()

        assertThat(stream.received, anyElement(containsSubstring("""window.location.assign("/")""")))
        assertThat(stream.closed, equalTo(true))
    }

    @Test
    fun `a deleted tenant's viewers go where their page sends a refused viewer`() {
        val stream = watching(toLobby, acme)

        tenancy.delete(acme)
        scheduler.runUntilIdle()

        assertThat(stream.received, anyElement(containsSubstring("""window.location.assign("/lobby")""")))
    }

    @Test
    fun `deleting a tenant leaves another tenant's pages open`() {
        val stream = watching(page, globex)

        tenancy.delete(acme)
        scheduler.runUntilIdle()

        assertThat(stream.received.filter { it.contains("window.location.assign") }, isEmpty)
        assertThat(stream.closed, equalTo(false))
    }

    @Test
    fun `a delete the app rejects leaves the tenant's pages open`() {
        val refusing = Tenancy<Unit, Unit, Company>(
            infra,
            Operation(OperationName.of("create"), { null }) { tracker, _, _ -> Changes.of(emptySet(), Company(TenantId.of("initech")).also(tracker.tables.record(Company::class)::insert)) },
            Operation(OperationName.of("close"), { null }) { _, _, _ -> Rejected(FieldName.of("company"), "Not today") },
        )
        val initech = TenantId.of("initech")
        refusing.create(initech, Unit, Unit)
        val stream = watching(Page(Workspace(refusing, "/{company}", { initech }, { Uri.of("/") }), layout), initech)

        refusing.delete(initech, Unit)
        scheduler.runUntilIdle()

        assertThat(stream.closed, equalTo(false))
    }
}
