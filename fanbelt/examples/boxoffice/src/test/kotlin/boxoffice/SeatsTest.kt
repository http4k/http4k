package boxoffice

import boxoffice.domain.Actor
import boxoffice.domain.Layout
import boxoffice.domain.Opening
import boxoffice.domain.SeatRef
import boxoffice.domain.ShowSeat
import boxoffice.feature.BoxOfficeFeature
import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.fanbelt.testing.TestTenant
import org.http4k.fanbelt.testing.Verdict
import org.junit.jupiter.api.Test

class SeatsTest {
    private val tenant = TestTenant()
    private val boxOffice = BoxOfficeFeature(tenant.clock, tenant.random)

    init {
        tenant { given(boxOffice.open, Actor.System, Opening(tenant.id, mapOf(SHOW to Layout(rows = 2, seatsPerRow = 3)))) }
    }

    @Test
    fun `a well-formed seat the show doesn't have can't be reserved`() {
        tenant {
            val show = read(boxOffice.shows).first().id
            val ann = Actor.Fan(viewerNamed("ann"))

            assertThat(execute(boxOffice.reserve, ann, ShowSeat(show, SeatRef.of("B3"))), equalTo(Verdict.Accepted))
            assertThat(execute(boxOffice.reserve, ann, ShowSeat(show, SeatRef.of("C1"))), equalTo(Verdict.Rejected("No such seat at this show")))
        }
    }
}
