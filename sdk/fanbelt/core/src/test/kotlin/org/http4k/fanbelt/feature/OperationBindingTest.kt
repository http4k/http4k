package org.http4k.fanbelt.feature

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.containsSubstring
import com.natpryce.hamkrest.equalTo
import org.http4k.core.Method.POST
import org.http4k.core.Request
import org.http4k.core.Status.Companion.ACCEPTED
import org.http4k.core.Status.Companion.BAD_REQUEST
import org.http4k.core.Uri
import org.http4k.fanbelt.acmeWorkspace
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.input.FieldName
import org.http4k.fanbelt.input.GoTo
import org.http4k.fanbelt.input.Statuses
import org.http4k.fanbelt.tenancy.execute
import org.http4k.fanbelt.testing.infrastructure.TestScheduler
import org.http4k.lens.Path
import org.http4k.lens.int
import org.http4k.routing.bind
import org.http4k.routing.routes
import org.http4k.testing.ApprovalTest
import org.http4k.testing.Approver
import org.http4k.testing.assertApproved
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import java.util.concurrent.CopyOnWriteArrayList

@ExtendWith(ApprovalTest::class)
class OperationBindingTest {
    private data class Signals(val note: String = "")

    private object Counter : Feature<Unit, Unit>({}) {
        val added = CopyOnWriteArrayList<Int>()

        val add by operation { _, _, n: Int ->
            if (n < 0) return@operation Rejected(FieldName.of("n"), "Count up")
            added += n
            Changes.none()
        }
    }

    private val infra = AppInfra(AppRuntime(scheduler = TestScheduler())).apply { start() }
    private val workspace = acmeWorkspace(infra)
    private val n = Path.int().of("n")

    @Test
    fun `an operation with no actor is bound without one`() {
        Counter.added.clear()
        val app = routes(
            "/add/{n}" bind POST to workspace.execute(Counter.add, input = n),
            "/signalled/{n}" bind POST to workspace.execute(Counter.add, n) { _: Signals, n -> n },
        )

        app(Request(POST, "/add/3"))
        app(Request(POST, "/signalled/4").body("{}"))

        assertThat(Counter.added, equalTo(listOf(3, 4)))
    }

    @Test
    fun `the input is built from the signals and the key the request gives`() {
        Counter.added.clear()
        val app = routes("/add/{n}" bind POST to workspace.execute(Counter.add, n) { signals: Signals, n -> n + signals.note.length })

        app(Request(POST, "/add/3").body("""{"note":"ab"}"""))

        assertThat(Counter.added, equalTo(listOf(5)))
    }

    @Test
    fun `the input can come from the signals alone`() {
        Counter.added.clear()
        val app = routes("/add" bind POST to workspace.execute(Counter.add) { signals: Signals -> signals.note.length })

        app(Request(POST, "/add").body("""{"note":"abc"}"""))

        assertThat(Counter.added, equalTo(listOf(3)))
    }

    @Test
    fun `a key that doesn't parse is a bad request, with signals too`() {
        val app = routes("/add/{n}" bind POST to workspace.execute(Counter.add, n) { _: Signals, n -> n })

        assertThat(app(Request(POST, "/add/three").body("{}")).status, equalTo(BAD_REQUEST))
    }

    @Test
    fun `input that doesn't parse is a bad request, as it is for a page`() {
        val app = routes("/add/{n}" bind POST to workspace.execute(Counter.add, input = n))

        assertThat(app(Request(POST, "/add/three")).status, equalTo(BAD_REQUEST))
    }

    @Test
    fun `a machine caller gets statuses, and a rejection's errors as text`() {
        val app = routes("/add/{n}" bind POST to workspace.execute(Counter.add, Statuses(), n))

        assertThat(app(Request(POST, "/add/3")).status, equalTo(ACCEPTED))
        assertThat(app(Request(POST, "/add/-1")).let { it.status to it.bodyString() }, equalTo(BAD_REQUEST to "Count up"))
    }

    @Test
    fun `an accepted operation puts the signals it resets back to their defaults, and clears the errors shown`(approver: Approver) {
        val app = routes("/add" bind POST to workspace.execute(Counter.add, reset = setOf(Signals::note)) { signals: Signals -> signals.note.length })

        approver.assertApproved(app(Request(POST, "/add").body("""{"note":"abc","errors":{"n":"Count up"}}""")).bodyString())
    }

    @Test
    fun `an operation bound with GoTo sends the browser where its result says, and shows a refusal where it is`() {
        val app = routes("/add/{n}" bind POST to workspace.execute(Counter.add, { }, n, feedback = GoTo { Uri.of("/counted") }) { _: Signals, n -> n })

        assertThat(app(Request(POST, "/add/3").body("{}")).bodyString(), containsSubstring("""window.location.assign("/counted")"""))
        assertThat(app(Request(POST, "/add/-1").body("{}")).bodyString(), containsSubstring("""{"errors":{"n":"Count up"}}"""))
    }
}
