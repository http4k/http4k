package sl4k.feature

import org.http4k.fanbelt.feature.Changes
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.tenancy.Tenancy
import sl4k.domain.Founding
import sl4k.store.ChatTables

/**
 * The teams that exist, each founded with the channels it opens with.
 */
class Teams(infra: AppInfra, runtime: AppRuntime) : Tenancy<Chat, Unit>(infra, { tables -> Chat(ChatTables(tables), runtime.clock, runtime.random) }) {
    val found by creating { chat, _, founding: Founding ->
        chat.found(founding)
        Changes.none()
    }
}
