package boxoffice.feature

import boxoffice.store.BoxOfficeTables
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.tenancy.Tenancy

/**
 * The theatres that exist, each opened by the box office.
 */
fun Theatres(infra: AppInfra, boxOffice: BoxOfficeFeature) = Tenancy(infra, BoxOfficeTables.all, boxOffice.open)
