package org.http4k.fanbelt.tenancy

import dev.forkhandles.values.Value
import org.http4k.core.HttpHandler
import org.http4k.core.PolyHandler
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.BAD_REQUEST
import org.http4k.core.Status.Companion.FORBIDDEN
import org.http4k.core.Status.Companion.NOT_FOUND
import org.http4k.core.Uri
import org.http4k.core.appendToPath
import org.http4k.core.then
import org.http4k.fanbelt.bus.Subscription
import org.http4k.fanbelt.events.reported
import org.http4k.fanbelt.feature.ActorKey
import org.http4k.fanbelt.feature.Allowed
import org.http4k.fanbelt.feature.Operation
import org.http4k.fanbelt.feature.ReadRefused
import org.http4k.fanbelt.feature.Refusal
import org.http4k.fanbelt.feature.Rule
import org.http4k.fanbelt.feature.refusal
import org.http4k.fanbelt.feature.resets
import org.http4k.fanbelt.http.Guard
import org.http4k.fanbelt.input.ErrorSignals
import org.http4k.fanbelt.input.Feedback
import org.http4k.fanbelt.input.SignalsJson.datastarModel
import org.http4k.fanbelt.input.lensOrNull
import org.http4k.fanbelt.page.Existence
import org.http4k.fanbelt.state.PresenceState
import org.http4k.lens.Path
import org.http4k.lens.value
import org.http4k.routing.bind
import org.http4k.routing.poly
import kotlin.reflect.KProperty1

/**
 * Routes each request to its tenant's Scope.
 */
class Workspace(
    private val tenancy: Tenancy<*, *, *>,
    private val template: String,
    private val tenant: (Request) -> TenantId,
    private val root: (TenantId) -> Uri,
) {
    /**
     * Takes the tenant from the template's path variable, such as `/{tenant}`.
     */
    constructor(tenancy: Tenancy<*, *, *>, template: String) : this(
        tenancy,
        template,
        Path.value(TenantId).of(variableIn(template)),
        { tenant -> Uri.of(variable.replace(template, tenant.value)).appendToPath("/") },
    )

    internal val infra get() = tenancy.infra

    fun routes(tenantRoutes: PolyHandler) = poly(template bind knownTenant.then(tenantRoutes))

    internal fun scope(request: Request) = infra.scope(tenant(request))

    /**
     * The root of the request's tenant.
     */
    fun uri(request: Request) = uri(tenant(request))

    /**
     * The root of a tenant.
     */
    fun uri(tenant: TenantId): Uri = root(tenant)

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
     * For a handler that needs what the rule found and the key.
     */
    fun <Actor : Any, Key : Any, Found> read(
        rule: Rule<Actor, Key, Found>,
        actor: (Request) -> Actor,
        key: (Request) -> Key,
        respond: (Found, Key) -> Response,
    ): HttpHandler = read(rule, actor, key) { found, _: Actor, key -> respond(found, key) }

    /**
     * For a rule with no key, and a handler that needs what it found and the actor.
     */
    fun <Actor : Any, Found> read(
        rule: Rule<Actor, Unit, Found>,
        actor: (Request) -> Actor,
        respond: (Found, Actor) -> Response,
    ): HttpHandler = read(rule, actor, { }) { found, actor: Actor, _ -> respond(found, actor) }

    /**
     * For a rule with no key, and a handler that needs only what it found.
     */
    fun <Actor : Any, Found> read(
        rule: Rule<Actor, Unit, Found>,
        actor: (Request) -> Actor,
        respond: (Found) -> Response,
    ): HttpHandler = read(rule, actor, { }) { found, _: Actor, _ -> respond(found) }

    /**
     * Input from the request's signals and the key the request gives.
     */
    inline fun <Actor, reified Signals : Any, Key, Input, Result : Any> execute(
        operation: Operation<Actor, Input, Result>,
        noinline actor: (Request) -> Actor,
        noinline key: (Request) -> Key,
        reset: Set<KProperty1<Signals, *>> = emptySet(),
        feedback: Feedback<Result> = ErrorSignals(),
        crossinline input: (Signals, Key) -> Input,
    ): HttpHandler = operation.handler(this, feedback, resets(reset)) { request -> actor(request) to input(request.datastarModel<Signals>(), key(request)) }

    /**
     * Input from the request's signals alone.
     */
    inline fun <Actor, reified Signals : Any, Input, Result : Any> execute(
        operation: Operation<Actor, Input, Result>,
        noinline actor: (Request) -> Actor,
        reset: Set<KProperty1<Signals, *>> = emptySet(),
        feedback: Feedback<Result> = ErrorSignals(),
        crossinline input: (Signals) -> Input,
    ): HttpHandler = operation.handler(this, feedback, resets(reset)) { request -> actor(request) to input(request.datastarModel<Signals>()) }

    /**
     * Input from the request.
     */
    fun <Actor, Input, Result : Any> execute(
        operation: Operation<Actor, Input, Result>,
        actor: (Request) -> Actor,
        feedback: Feedback<Result> = ErrorSignals(),
        input: (Request) -> Input,
    ): HttpHandler = operation.handler(this, feedback, emptyMap()) { request -> actor(request) to input(request) }

    /**
     * With no actor; input from the request's signals and the key the request gives.
     */
    @JvmName("executeWithNoActor")
    inline fun <reified Signals : Any, Key, Input, Result : Any> execute(
        operation: Operation<Unit, Input, Result>,
        noinline key: (Request) -> Key,
        reset: Set<KProperty1<Signals, *>> = emptySet(),
        feedback: Feedback<Result> = ErrorSignals(),
        crossinline input: (Signals, Key) -> Input,
    ): HttpHandler = execute(operation, { _: Request -> }, key, reset, feedback, input)

    /**
     * With no actor; input from the request's signals alone.
     */
    @JvmName("executeWithNoActorOrKey")
    inline fun <reified Signals : Any, Input, Result : Any> execute(
        operation: Operation<Unit, Input, Result>,
        reset: Set<KProperty1<Signals, *>> = emptySet(),
        feedback: Feedback<Result> = ErrorSignals(),
        crossinline input: (Signals) -> Input,
    ): HttpHandler = execute(operation, { _: Request -> }, reset, feedback, input)

    /**
     * With no actor; input from the request.
     */
    @JvmName("executeWithNoActorFromRequest")
    fun <Input, Result : Any> execute(
        operation: Operation<Unit, Input, Result>,
        feedback: Feedback<Result> = ErrorSignals(),
        input: (Request) -> Input,
    ): HttpHandler = execute(operation, { _: Request -> }, feedback, input)

    /**
     * Carries a value in a presence under the key.
     */
    fun <Key : Any, Member : Value<Primitive>, Primitive : Any, Carried : Value<*>> carry(
        presence: PresenceState<Key, Member, Primitive, Carried>,
        actor: (Request) -> Member,
        key: (Request) -> Key,
        value: (Request) -> Carried,
    ): HttpHandler = presence.carry(this, actor, key, value)

    /**
     * Carries a value in a presence with no key.
     */
    fun <Member : Value<Primitive>, Primitive : Any, Carried : Value<*>> carry(
        presence: PresenceState<Unit, Member, Primitive, Carried>,
        actor: (Request) -> Member,
        value: (Request) -> Carried,
    ): HttpHandler = carry(presence, actor, { }, value)

    internal fun whileExists(scope: Scope, gone: () -> Unit): Subscription = Existence(scope, tenancy.record, gone)

    private fun known(request: Request) = lensOrNull { tenant(request) }?.let { tenant -> tenancy.read { it.get(tenant) } } != null

    private val knownTenant = Guard({ Response(NOT_FOUND) }) { it.takeIf(::known) }
}

private val variable = Regex("\\{([^}:]+)[^}]*}")

private fun variableIn(template: String) =
    variable.find(template)?.groupValues?.get(1) ?: error("a workspace template needs a {variable} for the tenant: $template")
