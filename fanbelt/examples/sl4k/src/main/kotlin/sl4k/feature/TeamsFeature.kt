package sl4k.feature

import org.http4k.fanbelt.feature.Changes
import org.http4k.fanbelt.feature.Feature
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.tenancy.Tenancy
import sl4k.domain.Founding
import sl4k.store.ChatTables

/**
 * Founds teams, each with the channels it opens with.
 */
class TeamsFeature(runtime: AppRuntime) : Feature<Chat, Unit>({ tables -> Chat(ChatTables(tables), runtime.clock, runtime.random) }) {
    val found by operation { chat, _, founding: Founding -> Changes.of(emptySet(), chat.found(founding)) }
}

/**
 * The teams that exist, each founded by the app.
 */
fun Teams(infra: AppInfra, runtime: AppRuntime) = Tenancy(infra, ChatTables.all, TeamsFeature(runtime).found)
