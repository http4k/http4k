package org.http4k.fanbelt.tenancy

import dev.forkhandles.values.Value
import org.http4k.core.HttpHandler
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.fanbelt.feature.Changes
import org.http4k.fanbelt.feature.Operation
import org.http4k.fanbelt.feature.Outcome
import org.http4k.fanbelt.feature.Refusal
import org.http4k.fanbelt.feature.Rejected
import org.http4k.fanbelt.feature.Rule
import org.http4k.fanbelt.feature.status
import org.http4k.fanbelt.input.ErrorSignals
import org.http4k.fanbelt.input.Feedback
import org.http4k.fanbelt.input.SignalsJson
import org.http4k.fanbelt.input.SignalsJson.datastarModel
import org.http4k.fanbelt.state.PresenceState
import org.http4k.fanbelt.store.Directory
import org.http4k.fanbelt.store.Tenants
import kotlin.reflect.KProperty1

/**
 * Creates a tenant with a creation that has no actor.
 */
fun <Input> Workspace.create(creation: Creating<Unit, Input>, tenant: TenantId, input: Input) = create(creation, tenant, Unit, input)

/**
 * Creates a tenant with a creation that has no actor or input.
 */
fun Workspace.create(creation: Creating<Unit, Unit>, tenant: TenantId) = create(creation, tenant, Unit, Unit)

/**
 * Deletes a tenant with a deletion that has no actor.
 */
fun Workspace.delete(deletion: Deleting<Unit>, tenant: TenantId) = delete(deletion, tenant, Unit)

/**
 * Reads the tenants, across every tenant.
 */
fun <R> Workspace.directory(block: (Directory<Tenant>) -> R): R = directory(Tenants.TABLE, Tenant::class, block)

/**
 * For a handler that needs what the rule found and the key.
 */
fun <Actor : Any, Key : Any, Found> Workspace.read(
    rule: Rule<Actor, Key, Found>,
    actor: (Request) -> Actor,
    key: (Request) -> Key,
    respond: (Found, Key) -> Response,
): HttpHandler = read(rule, actor, key) { found, _: Actor, key -> respond(found, key) }

/**
 * For a rule with no key, and a handler that needs what it found and the actor.
 */
fun <Actor : Any, Found> Workspace.read(
    rule: Rule<Actor, Unit, Found>,
    actor: (Request) -> Actor,
    respond: (Found, Actor) -> Response,
): HttpHandler = read(rule, actor, { }) { found, actor: Actor, _ -> respond(found, actor) }

/**
 * For a rule with no key, and a handler that needs only what it found.
 */
fun <Actor : Any, Found> Workspace.read(
    rule: Rule<Actor, Unit, Found>,
    actor: (Request) -> Actor,
    respond: (Found) -> Response,
): HttpHandler = read(rule, actor, { }) { found, _: Actor, _ -> respond(found) }

/**
 * Input from the request's signals and the key the request gives.
 */
inline fun <Actor, reified Signals : Any, Key, Input, Result : Any> Workspace.execute(
    operation: Operation<Actor, Input, Result>,
    noinline actor: (Request) -> Actor,
    noinline key: (Request) -> Key,
    reset: Set<KProperty1<Signals, *>> = emptySet(),
    feedback: Feedback<Result> = ErrorSignals(),
    crossinline input: (Signals, Key) -> Input,
): HttpHandler = handle(operation, feedback, resets(reset)) { request -> actor(request) to input(request.datastarModel<Signals>(), key(request)) }

/**
 * Input from the request's signals alone.
 */
inline fun <Actor, reified Signals : Any, Input, Result : Any> Workspace.execute(
    operation: Operation<Actor, Input, Result>,
    noinline actor: (Request) -> Actor,
    reset: Set<KProperty1<Signals, *>> = emptySet(),
    feedback: Feedback<Result> = ErrorSignals(),
    crossinline input: (Signals) -> Input,
): HttpHandler = execute(operation, actor, { }, reset, feedback) { signals: Signals, _: Unit -> input(signals) }

/**
 * Input from the request.
 */
fun <Actor, Input, Result : Any> Workspace.execute(
    operation: Operation<Actor, Input, Result>,
    actor: (Request) -> Actor,
    feedback: Feedback<Result> = ErrorSignals(),
    input: (Request) -> Input,
): HttpHandler = handle(operation, feedback, emptyMap()) { request -> actor(request) to input(request) }

/**
 * With no actor; input from the request's signals and the key the request gives.
 */
@JvmName("executeWithNoActor")
inline fun <reified Signals : Any, Key, Input, Result : Any> Workspace.execute(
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
inline fun <reified Signals : Any, Input, Result : Any> Workspace.execute(
    operation: Operation<Unit, Input, Result>,
    reset: Set<KProperty1<Signals, *>> = emptySet(),
    feedback: Feedback<Result> = ErrorSignals(),
    crossinline input: (Signals) -> Input,
): HttpHandler = execute(operation, { _: Request -> }, reset, feedback, input)

/**
 * With no actor; input from the request.
 */
@JvmName("executeWithNoActorFromRequest")
fun <Input, Result : Any> Workspace.execute(
    operation: Operation<Unit, Input, Result>,
    feedback: Feedback<Result> = ErrorSignals(),
    input: (Request) -> Input,
): HttpHandler = execute(operation, { _: Request -> }, feedback, input)

/**
 * Carries a value in a presence with no key.
 */
fun <Member : Value<Primitive>, Primitive : Any, Carried : Value<*>> Workspace.carry(
    presence: PresenceState<Unit, Member, Primitive, Carried>,
    actor: (Request) -> Member,
    value: (Request) -> Carried,
): HttpHandler = carry(presence, actor, { }, value)

@PublishedApi
internal inline fun <reified Signals : Any> resets(reset: Set<KProperty1<Signals, *>>): Map<String, Any?> {
    val defaults = SignalsJson.asA<Signals>("{}")
    return reset.associate { it.name to it.get(defaults) }
}

@PublishedApi
internal fun <Result : Any> Outcome<Result>.respond(request: Request, feedback: Feedback<Result>, reset: Map<String, Any?>): Response = when (this) {
    is Changes -> feedback.accepted(request, result, reset)
    is Rejected -> feedback.rejected(request, this)
    is Refusal -> Response(status)
}
