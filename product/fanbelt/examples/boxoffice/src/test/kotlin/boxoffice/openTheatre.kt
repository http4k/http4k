package boxoffice

import boxoffice.domain.Actor
import boxoffice.domain.Layout
import boxoffice.domain.Opening
import boxoffice.domain.ShowTitle
import boxoffice.feature.BoxOfficeFeature
import boxoffice.feature.Theatres
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.tenancy.TenantId

fun openTheatre(infra: AppInfra, theatre: String, vararg shows: Pair<ShowTitle, Layout>) {
    Theatres(BoxOfficeFeature(infra.runtime.clock, infra.runtime.random)).open(
        infra,
        TenantId.of(theatre), Actor.System, Opening(mapOf(*shows))
    )
}

