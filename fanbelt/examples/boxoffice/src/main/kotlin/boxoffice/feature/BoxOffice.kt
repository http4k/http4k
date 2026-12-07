package boxoffice.feature

import boxoffice.domain.Booking
import boxoffice.domain.Opening
import boxoffice.domain.RESERVED_FOR
import boxoffice.domain.Show
import boxoffice.domain.ShowId
import boxoffice.domain.ShowSeat
import boxoffice.domain.Theatre
import boxoffice.domain.ViewerId
import boxoffice.store.BoxOfficeTables
import dev.forkhandles.values.random
import org.http4k.fanbelt.store.eq
import java.time.Clock
import java.util.Random

class BoxOffice(private val tables: BoxOfficeTables, private val clock: Clock, private val random: Random) {
    fun open(opening: Opening): Theatre {
        val theatre = Theatre(opening.theatre, clock.instant()).also(tables.theatre::insert)
        opening.shows.forEach { (title, layout) -> tables.shows.insert(Show(ShowId.random(random), title, layout)) }
        return theatre
    }

    fun shows() = tables.shows.page().items

    fun show(id: ShowId) = tables.shows.get(id)

    fun bookings(show: ShowId) = tables.bookings.page(Booking::show eq show).items

    fun stillHeld(bookings: List<Booking>) = bookings.filter { it.holdsSeatAt(clock.instant()) }

    fun booking(pick: ShowSeat) = tables.bookings.get(pick)?.takeIf { it.holdsSeatAt(clock.instant()) }

    fun reserve(pick: ShowSeat, fan: ViewerId) {
        val booking = Booking(pick, fan, clock.instant() + RESERVED_FOR)
        if (tables.bookings.get(booking.id) == null) tables.bookings.insert(booking) else tables.bookings.update(booking.id) { booking }
    }

    fun release(booking: Booking) = tables.bookings.delete(booking.id)
}
