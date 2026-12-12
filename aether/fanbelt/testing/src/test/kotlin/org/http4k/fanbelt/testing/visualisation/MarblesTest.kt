package org.http4k.fanbelt.testing.visualisation

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.events.Event
import org.http4k.fanbelt.acme
import org.http4k.fanbelt.bus.Topic
import org.http4k.fanbelt.events.Executed
import org.http4k.fanbelt.events.Patched
import org.http4k.fanbelt.events.Published
import org.http4k.fanbelt.events.Redrawn
import org.http4k.fanbelt.events.eventTenant
import org.http4k.fanbelt.feature.Changes
import org.http4k.fanbelt.feature.Denied
import org.http4k.fanbelt.feature.OperationName
import org.http4k.fanbelt.feature.Rejected
import org.http4k.fanbelt.input.FieldName
import org.http4k.fanbelt.page.RedrawWaited
import org.http4k.fanbelt.page.RegionId
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.fanbelt.testing.visualisation.Marble.Kind
import org.http4k.testing.ApprovalTest
import org.http4k.testing.Approver
import org.http4k.testing.assertApproved
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import java.time.Duration

@ExtendWith(ApprovalTest::class)
class MarblesTest {

    @Test
    fun `each actor's operation, topic, region and actor's browser in a tenant gets a lane, and each trace a column, in the order they happened`() {
        val traces = listOf(
            Executed(OperationName.of("reserve"), "ann", null, Changes.of(setOf(Topic.of("seats")))),
            Published(Topic.of("seats")),
            RedrawWaited(RegionId.of("seats"), Duration.ofMillis(1)),
            Redrawn(RegionId.of("seats"), null, true),
            Patched(RegionId.of("seats"), "ann", true),
            Patched(RegionId.of("seats"), "bob", true),
            Executed(OperationName.of("reserve"), "bob", null, Rejected(FieldName.of("seat"), "Someone just took F12")),
            Executed(OperationName.of("release"), "bob", null, Denied),
            Published(Topic.of("seats")),
            Redrawn(RegionId.of("seats"), null, false),
        ).map { eventTenant(acme, it) }

        assertThat(ascii(Timeline.of(traces)), equalTo("""
            ann reserve @acme  -✓----------------
            bob reserve @acme  -----------✗------
            bob release @acme  -------------⊘----
            seats @acme        ---●-----------●--
            #seats @acme       -----●-----------○
            ann #seats @acme   -------●----------
            bob #seats @acme   ---------●--------
        """.trimIndent()))
    }

    @Test
    fun `each lane knows which stage of a change it shows`() {
        val traces = listOf(
            Executed(OperationName.of("reserve"), "ann", null, Changes.of(setOf(Topic.of("seats")))),
            Published(Topic.of("seats")),
            Redrawn(RegionId.of("seats"), null, true),
            Patched(RegionId.of("seats"), "ann", true),
        )

        assertThat(Timeline.of(traces).lanes.map { it.name to it.stage }, equalTo(listOf(
            "ann reserve" to Stage.Acted,
            "seats" to Stage.Published,
            "#seats" to Stage.Redrawn,
            "ann #seats" to Stage.Sent,
        )))
    }

    @Test
    fun `a change leads to the publishing of each topic it names, and a refusal leads nowhere`() {
        val traces = listOf(
            Executed(OperationName.of("reserve"), "ann", null, Changes.of(setOf(Topic.of("seats"), Topic.of("basket")))),
            Published(Topic.of("seats")),
            Published(Topic.of("basket")),
            Executed(OperationName.of("reserve"), "bob", null, Rejected(FieldName.of("seat"), "Someone just took F12")),
            Executed(OperationName.of("release"), "bob", null, Denied),
            Published(Topic.of("seats")),
        )

        assertThat(Timeline.of(traces).links(), equalTo(listOf(0 to 1, 0 to 2)))
    }

    @Test
    fun `a publish leads to every redraw before the next operation`() {
        val traces = listOf(
            Executed(OperationName.of("reserve"), "ann", null, Changes.of(setOf(Topic.of("seats")))),
            Published(Topic.of("seats")),
            Redrawn(RegionId.of("seats"), null, true),
            Redrawn(RegionId.of("basket"), "ann", false),
            Executed(OperationName.of("reserve"), "bob", null, Changes.of(setOf(Topic.of("seats")))),
            Published(Topic.of("seats")),
            Redrawn(RegionId.of("seats"), null, true),
        )

        assertThat(Timeline.of(traces).links(), equalTo(listOf(0 to 1, 1 to 2, 1 to 3, 4 to 5, 5 to 6)))
    }

    @Test
    fun `a redraw that changed leads to its region's patches, only for the person its key names, and one with nothing new leads nowhere`() {
        val traces = listOf(
            Executed(OperationName.of("reserve"), "Fan(ann)", null, Changes.of(setOf(Topic.of("seats")))),
            Published(Topic.of("seats")),
            Redrawn(RegionId.of("seats"), "show", true),
            Redrawn(RegionId.of("basket"), "Shopper(ann)", true),
            Redrawn(RegionId.of("basket"), "Shopper(bob)", false),
            Patched(RegionId.of("basket"), "Fan(ann)", true),
            Patched(RegionId.of("seats"), "Fan(ann)", true),
            Patched(RegionId.of("seats"), "Fan(bob)", true),
        )
        val aliases = mapOf("Shopper(ann)" to "ann", "Fan(ann)" to "ann", "Shopper(bob)" to "bob", "Fan(bob)" to "bob")

        assertThat(Timeline.of(traces, aliases).links(), equalTo(listOf(0 to 1, 1 to 2, 1 to 3, 1 to 4, 2 to 6, 2 to 7, 3 to 5)))
    }

    @Test
    fun `each tenant's changes lead only to what happens in that tenant`() {
        val globex = TenantId.of("globex")
        val traces = listOf<Event>(
            eventTenant(acme, Executed(OperationName.of("reserve"), "ann", null, Changes.of(setOf(Topic.of("seats"))))),
            eventTenant(globex, Executed(OperationName.of("reserve"), "cat", null, Changes.of(setOf(Topic.of("seats"))))),
            eventTenant(acme, Published(Topic.of("seats"))),
            eventTenant(globex, Published(Topic.of("seats"))),
            eventTenant(acme, Redrawn(RegionId.of("seats"), null, true)),
            eventTenant(globex, Redrawn(RegionId.of("seats"), null, true)),
        )

        assertThat(Timeline.of(traces).links(), equalTo(listOf(0 to 2, 1 to 3, 2 to 4, 3 to 5)))
    }

    @Test
    fun `aliases make keys readable wherever they appear in a lane's name, longest first`() {
        val show = "bb1ad573"
        val traces = listOf(
            Published(Topic.of("bookings:$show")),
            Redrawn(RegionId.of("basket"), "Shopper(show=$show, fan=f00d)", false),
        )

        assertThat(ascii(Timeline.of(traces, mapOf(show to "Midnight Owls", "Shopper(show=$show, fan=f00d)" to "ann"))), equalTo("""
            bookings:Midnight Owls  -●--
            #basket(ann)            ---○
        """.trimIndent()))
    }

    @Test
    fun `browsers whose page doesn't say who they are for share a lane, and aliases name who acted`() {
        val traces = listOf(
            Executed(OperationName.of("reserve"), "Fan(id=f00d)", null, Changes.of(emptySet())),
            Patched(RegionId.of("seats"), null, true),
            Patched(RegionId.of("seats"), null, false),
            Patched(RegionId.of("seats"), "Fan(id=f00d)", true),
        )

        assertThat(ascii(Timeline.of(traces, mapOf("Fan(id=f00d)" to "ann"))), equalTo("""
            ann reserve     -✓------
            browser #seats  ---●-○--
            ann #seats      -------●
        """.trimIndent()))
    }

    @Test
    fun `the same thing in two tenants gets a lane in each`() {
        val traces = listOf<Event>(
            eventTenant(acme, Published(Topic.of("seats"))),
            eventTenant(TenantId.of("globex"), Published(Topic.of("seats"))),
        )

        assertThat(ascii(Timeline.of(traces)), equalTo("""
            seats @acme    -●--
            seats @globex  ---●
        """.trimIndent()))
    }

    @Test
    fun `the html render groups lanes by stage, draws a line from each marble to what it led to, and colours each tenant`(approver: Approver) {
        val timeline = Timeline(
            listOf(
                Lane("ann reserve @acme", listOf(Marble(0, Kind.Changes, listOf(2)), Marble(6, Kind.Denied)), Stage.Acted, "acme"),
                Lane("cat reserve @globex", listOf(Marble(1, Kind.Rejected)), Stage.Acted, "globex"),
                Lane("seats @acme", listOf(Marble(2, Kind.Happened, listOf(3, 4))), Stage.Published, "acme"),
                Lane("#seats @acme", listOf(Marble(3, Kind.Happened, listOf(5))), Stage.Redrawn, "acme"),
                Lane("#basket(<bob>) @acme", listOf(Marble(4, Kind.Dropped)), Stage.Redrawn, "acme"),
                Lane("ann #seats @acme", listOf(Marble(5, Kind.Happened)), Stage.Sent, "acme"),
            ),
            columns = 7,
        )

        val render = HtmlMarbles.render("Seats - two fans", timeline)

        assertThat(render.title to render.format, equalTo("Seats - two fans" to "HTML"))
        approver.assertApproved(render.content)
    }

    private fun ascii(timeline: Timeline) = AsciiMarbles.render("marbles", timeline).content

    private fun Timeline.links() = lanes.flatMap { it.marbles }.flatMap { marble -> marble.leadsTo.map { marble.column to it } }.sortedBy { it.first }
}
