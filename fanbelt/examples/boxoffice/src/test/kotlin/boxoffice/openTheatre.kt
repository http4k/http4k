package boxoffice

import boxoffice.domain.Actor
import boxoffice.domain.Layout
import boxoffice.domain.Opening
import boxoffice.domain.ShowTitle
import boxoffice.feature.BoxOfficeFeature
import boxoffice.feature.Theatres
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.tenancy.TenantId
import java.util.Random

fun openTheatre(infra: AppInfra, runtime: AppRuntime, random: Random, theatre: String, vararg shows: Pair<ShowTitle, Layout>) {
    val id = TenantId.of(theatre)
    infra.create(Theatres(BoxOfficeFeature(runtime.clock, random)).open, id, Actor.System, Opening(mapOf(*shows)))
}

