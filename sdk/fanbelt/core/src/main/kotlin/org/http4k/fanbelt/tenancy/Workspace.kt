package org.http4k.fanbelt.tenancy

import dev.forkhandles.values.Value
import org.http4k.core.HttpHandler
import org.http4k.core.PolyHandler
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.BAD_REQUEST
import org.http4k.core.Status.Companion.FORBIDDEN
import org.http4k.core.Status.Companion.NOT_FOUND
import org.http4k.core.Status.Companion.NO_CONTENT
import org.http4k.core.Uri
import org.http4k.core.appendToPath
import org.http4k.core.then
import org.http4k.fanbelt.events.reported
import org.http4k.fanbelt.feature.ActorKey
import org.http4k.fanbelt.feature.Allowed
import org.http4k.fanbelt.feature.Operation
import org.http4k.fanbelt.feature.Outcome
import org.http4k.fanbelt.feature.ReadRefused
import org.http4k.fanbelt.feature.Refusal
import org.http4k.fanbelt.feature.Rule
import org.http4k.fanbelt.feature.refusal
import org.http4k.fanbelt.http.Guard
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.input.Feedback
import org.http4k.fanbelt.input.lensOrNull
import org.http4k.fanbelt.presence.CarryRefused
import org.http4k.fanbelt.state.PresenceState
import org.http4k.fanbelt.store.Directory
import org.http4k.fanbelt.store.Identified
import org.http4k.fanbelt.store.TableName
import org.http4k.fanbelt.store.directory
import org.http4k.fanbelt.store.tenantTable
import org.http4k.lens.Path
import org.http4k.lens.value
import org.http4k.routing.bind
import org.http4k.routing.poly
import kotlin.reflect.KClass

/**
 * Routes each request to its tenant's Scope.
 */
class Workspace(
    internal val infra: AppInfra,
    private val template: String,
    private val tenant: (Request) -> TenantId,
    private val root: (TenantId) -> Uri,
) {
    /**
     * Takes the tenant from the template's path variable, such as `/{tenant}`.
     */
    constructor(infra: AppInfra, template: String) : this(
        infra,
        template,
        Path.value(TenantId).of(variableIn(template)),
        { tenant -> Uri.of(variable.replace(template, tenant.value)).appendToPath("/") },
    )

    /**
     * Creates a tenant on the workspace's infra, with a creation the app's tenancy declares, as the actor.
     */
    fun <Actor, Input> create(creation: Creating<Actor, Input>, tenant: TenantId, actor: Actor, input: Input): Outcome<Tenant> =
        creation(infra, tenant, actor, input)

    /**
     * Deletes a tenant on the workspace's infra, with a deletion the app's tenancy declares, as the actor.
     */
    fun <Actor> delete(deletion: Deleting<Actor>, tenant: TenantId, actor: Actor): Outcome<Unit> = deletion(infra, tenant, actor)

    /**
     * Reads one of the app's tables keyed by tenant, across every tenant.
     */
    fun <T : Identified<TenantId>, R> directory(name: TableName, type: KClass<T>, block: (Directory<T>) -> R): R = infra.storage.directory(name, type, block)

    /**
     * The root of the request's tenant.
     */
    fun uri(request: Request) = uri(tenant(request))

    /**
     * The root of a tenant.
     */
    fun uri(tenant: TenantId): Uri = root(tenant)

    fun routes(tenantRoutes: PolyHandler) = poly(template bind knownTenant.then(tenantRoutes))

    internal fun scope(request: Request) = infra.scope(tenant(request))

    /**
     * For a handler that needs what the rule found, the actor and the key.
     */
    fun <Actor : Any, Key : Any, Found> read(
        rule: Rule<Actor, Key, Found>,
        actor: (Request) -> Actor,
        key: (Request) -> Key,
        respond: (Found, Actor, Key) -> Response,
    ): HttpHandler = { request ->
        when (val parsed = lensOrNull { ActorKey(actor(request), key(request)) }) {
            null -> Response(BAD_REQUEST)

            else -> {
                val scope = scope(request)
                when (val access = scope.read(rule, parsed)) {
                    is Allowed -> respond(access.found, parsed.actor, parsed.key)

                    else -> {
                        if (access is Refusal) scope.events(ReadRefused(rule.name, parsed.actor, parsed.key.reported(), access))
                        Response(access.refusal() ?: FORBIDDEN)
                    }
                }
            }
        }
    }

    /**
     * The one handler that runs an operation for a request: every `execute` route builds on it.
     */
    @PublishedApi
    internal fun <Actor, Input, Result : Any> handle(
        operation: Operation<Actor, Input, Result>,
        feedback: Feedback<Result>,
        resets: Map<String, Any?>,
        parse: (Request) -> Pair<Actor, Input>,
    ): HttpHandler = { request ->
        when (val parsed = lensOrNull { parse(request) }) {
            null -> Response(BAD_REQUEST)
            else -> scope(request).execute(operation, parsed.first, parsed.second).respond(request, feedback, resets)
        }
    }

    /**
     * Carries a value in a presence under the key.
     */
    fun <Key : Any, Member : Value<Primitive>, Primitive : Any, Carried : Value<*>> carry(
        presence: PresenceState<Key, Member, Primitive, Carried>,
        actor: (Request) -> Member,
        key: (Request) -> Key,
        value: (Request) -> Carried,
    ): HttpHandler = { request ->
        when (val parsed = lensOrNull { Triple(actor(request), key(request), value(request)) }) {
            null -> Response(BAD_REQUEST)

            else -> {
                val (actor, key, value) = parsed
                val scope = scope(request)
                if (presence.carry(scope, actor, key, value)) {
                    Response(NO_CONTENT)
                } else {
                    scope.events(CarryRefused(presence.name, actor, key.reported()))
                    Response(NOT_FOUND)
                }
            }
        }
    }

    private fun known(request: Request) = lensOrNull { tenant(request) }?.let { tenant ->
        infra.storage.read { it.tenantTable().get(tenant) } != null
    } == true

    private val knownTenant = Guard({ Response(NOT_FOUND) }) { it.takeIf(::known) }
}

private val variable = Regex("\\{([^}:]+)[^}]*}")

private fun variableIn(template: String) =
    variable.find(template)?.groupValues?.get(1) ?: error("a workspace template needs a {variable} for the tenant: $template")
