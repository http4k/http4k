package boxoffice.feature

import boxoffice.domain.Actor
import boxoffice.domain.Opening
import org.http4k.fanbelt.feature.Changes
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.tenancy.Tenancy

/**
 * The theatres that exist, each opened by the box office.
 */
class Theatres(infra: AppInfra, boxOffice: BoxOfficeFeature) : Tenancy<BoxOffice, Actor>(infra, boxOffice) {
    val open by creating { boxOffice, _, opening: Opening ->
        boxOffice.open(opening)
        Changes.none()
    }
}
