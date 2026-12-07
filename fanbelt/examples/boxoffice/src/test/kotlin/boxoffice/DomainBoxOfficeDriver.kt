package boxoffice

import boxoffice.domain.Actor
import boxoffice.domain.Layout
import boxoffice.domain.Opening
import boxoffice.domain.SeatRef
import boxoffice.domain.Shopper
import boxoffice.domain.ShowSeat
import boxoffice.domain.ShowTitle
import boxoffice.domain.Viewer
import boxoffice.domain.ViewerId
import boxoffice.fakes.FakePaymentProvider
import boxoffice.feature.BoxOfficeFeature
import boxoffice.feature.OrdersFeature
import boxoffice.feature.Theatres
import org.http4k.fanbelt.testing.TestTenant
import org.http4k.fanbelt.testing.infrastructure.TestRuntime
import java.time.Duration

class DomainBoxOfficeDriver : BoxOfficeDriver {
    private val provider = FakePaymentProvider()
    private val runtime = TestRuntime(http = provider)
    private val boxOffice = BoxOfficeFeature(runtime.clock, runtime.random)
    private val tenant = TestTenant(runtime).apply { given(Theatres(boxOffice).open, Actor.System, Opening(mapOf(SHOW to Layout(rows = 8, seatsPerRow = 12)))) }
    private val orders = OrdersFeature(boxOffice, tenant.runtime)

    init {
        tenant.runs(orders.charge)
    }

    override fun fan(name: String): Fan = DomainFan(viewerNamed(name))

    override fun tick(by: Duration) = tenant.tick(by)

    override fun cardsAreDeclined() = provider.declines()

    private inner class DomainFan(private val id: ViewerId) : Fan {
        override val name = Viewer(id).name
        private val actor = Actor.Fan(id)

        override fun watches(show: ShowTitle) {
            tenant.open(boxOffice.watch, actor, showNamed(show))
            sees(show)
            seesHeader(show)
            basket(show)
        }

        override fun reserved(show: ShowTitle, seat: SeatRef) = tenant.execute(boxOffice.reserve, actor, ShowSeat(showNamed(show), seat))

        override fun releases(show: ShowTitle, seat: SeatRef) = tenant.execute(boxOffice.release, actor, ShowSeat(showNamed(show), seat))

        override fun checksOut(show: ShowTitle) = tenant.execute(orders.checkout, actor, showNamed(show))

        override fun sees(show: ShowTitle): ShowSeen {
            val seats = tenant.read(boxOffice.seatMap, showNamed(show))!!.seats
            return ShowSeen(
                seats.filter { it.reservedBy == id }.map { it.seat }.toSet(),
                seats.filter { it.reservedBy != null && it.reservedBy != id }.map { it.seat }.toSet(),
            )
        }

        override fun seesHeader(show: ShowTitle): HeaderSeen {
            val header = tenant.read(boxOffice.header, showNamed(show))!!
            return HeaderSeen(header.seatsLeft, header.watching.map { Viewer(it).name }.toSet())
        }

        override fun basket(show: ShowTitle): BasketSeen {
            val basket = tenant.read(orders.basket, Shopper(showNamed(show), id))
            return BasketSeen(basket.reserved, basket.tickets.map { TicketsSeen(it.seats, it.status) })
        }

        private fun showNamed(title: ShowTitle) = tenant.read(boxOffice.shows).first { it.title == title }.id
    }
}
