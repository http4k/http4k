package org.http4k.fanbelt.infrastructure

import org.http4k.config.Environment
import org.http4k.fanbelt.bus.Backplane
import org.http4k.fanbelt.bus.LocalTransport
import org.http4k.fanbelt.bus.Transport
import org.http4k.fanbelt.feature.Changes
import org.http4k.fanbelt.feature.Outcome
import org.http4k.fanbelt.infrastructure.FanbeltSettings.FANBELT_BACKPLANE_HEAL
import org.http4k.fanbelt.infrastructure.FanbeltSettings.FANBELT_PRESENCE_HEARTBEAT
import org.http4k.fanbelt.infrastructure.FanbeltSettings.FANBELT_PRESENCE_TTL
import org.http4k.fanbelt.infrastructure.FanbeltSettings.FANBELT_REDRAW_LIMIT
import org.http4k.fanbelt.infrastructure.FanbeltSettings.FANBELT_STREAM_KEEPALIVE
import org.http4k.fanbelt.presence.Presence
import org.http4k.fanbelt.presence.PresenceBackend
import org.http4k.fanbelt.presence.SharedPresence
import org.http4k.fanbelt.presence.memory.InMemoryPresenceBackend
import org.http4k.fanbelt.state.topic
import org.http4k.fanbelt.store.Directory
import org.http4k.fanbelt.store.DocumentStorage
import org.http4k.fanbelt.store.Identified
import org.http4k.fanbelt.store.TableName
import org.http4k.fanbelt.store.Tenants
import org.http4k.fanbelt.store.memory.InMemoryDocumentStorage
import org.http4k.fanbelt.tenancy.Creating
import org.http4k.fanbelt.tenancy.Deleting
import org.http4k.fanbelt.tenancy.Existing
import org.http4k.fanbelt.tenancy.Scope
import org.http4k.fanbelt.tenancy.Tenant
import org.http4k.fanbelt.tenancy.TenantId
import java.util.concurrent.Semaphore
import kotlin.reflect.KClass

/**
 * The storage, bus and presence an app's features share.
 */
class AppInfra(
    val runtime: AppRuntime,
    transport: Transport = LocalTransport,
    presenceBackend: PresenceBackend = InMemoryPresenceBackend(),
    env: Environment = Environment.EMPTY,
    storage: (AppRuntime) -> DocumentStorage = { InMemoryDocumentStorage() },
) : Lifecycle {
    /**
     * Built from this runtime, so it reports to the app's events with whatever the app added to them.
     */
    val storage: DocumentStorage = storage(runtime)

    internal val bus = Backplane(transport, runtime, FANBELT_BACKPLANE_HEAL(env))
    internal val presence: Presence = SharedPresence(presenceBackend, bus, runtime.scheduler, runtime.clock, runtime.random, runtime.events, FANBELT_PRESENCE_TTL(env), FANBELT_PRESENCE_HEARTBEAT(env))

    internal val keepAlive = FANBELT_STREAM_KEEPALIVE(env)

    private val redrawing = Semaphore(FANBELT_REDRAW_LIMIT(env).value, true)

    fun scope(tenant: TenantId) = Scope(tenant, storage, bus, presence, redrawing, runtime)

    /**
     * Creates the tenant, then runs the creation in it, as the actor, to write its first facts.
     */
    fun <Actor, Input> create(creation: Creating<Actor, Input>, tenant: TenantId, actor: Actor, input: Input): Outcome<Tenant> =
        scope(tenant).execute(creation.operation, actor, input)

    /**
     * Creates the tenant with a creation that has no actor.
     */
    fun <Input> create(creation: Creating<Unit, Input>, tenant: TenantId, input: Input) = create(creation, tenant, Unit, input)

    /**
     * Creates the tenant with a creation that has no actor or input.
     */
    fun create(creation: Creating<Unit, Unit>, tenant: TenantId) = create(creation, tenant, Unit, Unit)

    /**
     * Runs the deletion in the tenant, as the actor, then deletes the tenant and all its rows.
     */
    fun <Actor> delete(deletion: Deleting<Actor>, tenant: TenantId, actor: Actor): Outcome<Unit> =
        scope(tenant).let { scope -> scope.execute(deletion.operation, actor, Unit).also { if (it is Changes) scope.bus.publish(Existing.tenant.topic()) } }

    /**
     * Deletes the tenant with a deletion that has no actor.
     */
    fun delete(deletion: Deleting<Unit>, tenant: TenantId) = delete(deletion, tenant, Unit)

    /**
     * Reads the tenants, across every tenant.
     */
    fun <R> read(block: (Directory<Tenant>) -> R): R = read(Tenants.TABLE, Tenant::class, block)

    /**
     * Reads one of the app's tables keyed by tenant, across every tenant.
     */
    fun <T : Identified<TenantId>, R> read(name: TableName, type: KClass<T>, block: (Directory<T>) -> R): R =
        storage.read { tenants -> tenants.globalTables().let { global -> block(Directory(global(name, type) { it }, global)) } }

    internal fun exists(tenant: TenantId) = storage.read { it.globalTables().tenants().get(tenant) } != null

    override fun start() {
        bus.start()
        presence.start()
    }

    override fun close() {
        listOf(presence, bus).forEach { runCatching { it.close() } }
    }
}
