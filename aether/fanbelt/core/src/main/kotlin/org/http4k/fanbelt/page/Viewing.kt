package org.http4k.fanbelt.page

import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status
import org.http4k.core.Status.Companion.FORBIDDEN
import org.http4k.core.Uri
import org.http4k.datastar.Element
import org.http4k.datastar.goToUnlessRedirecting
import org.http4k.fanbelt.bus.Subscription
import org.http4k.fanbelt.events.reported
import org.http4k.fanbelt.feature.Access
import org.http4k.fanbelt.feature.ActorKey
import org.http4k.fanbelt.feature.Allowed
import org.http4k.fanbelt.feature.Denied
import org.http4k.fanbelt.feature.Refusal
import org.http4k.fanbelt.feature.Rejected
import org.http4k.fanbelt.feature.Rule
import org.http4k.fanbelt.feature.map
import org.http4k.fanbelt.feature.refusal
import org.http4k.fanbelt.feature.status
import org.http4k.fanbelt.input.lensOrNull
import org.http4k.fanbelt.state.StateContext
import org.http4k.fanbelt.state.StateName
import org.http4k.fanbelt.state.reading
import org.http4k.fanbelt.state.snapshot
import org.http4k.fanbelt.tenancy.Scope
import org.http4k.lens.html

/**
 * Who a page admitted: the viewer, the page's key, and what its rule found.
 */
data class Admitted<out Actor, out Key, out Found>(val actor: Actor, val key: Key, val found: Found)

/**
 * Who may view a page, and what about.
 */
class Viewing<Actor, Key, Found> private constructor(
    internal val actor: (Request) -> Actor,
    private val key: (Request) -> Key,
    private val entry: Entry<Admitted<Actor, Key, Found>>,
    private val onConnect: (Scope, Admitted<Actor, Key, Found>) -> Subscription,
    private val leaveTo: (Request) -> Uri,
) {
    internal fun keyParses(request: Request) = lensOrNull { key(request) } != null

    internal fun read(ctx: StateContext<Unit>, request: Request) = entry.access(ctx, request)

    internal fun <R> answer(scope: Scope, request: Request, access: Access<R>, allowed: (R) -> Response): Response = when (access) {
        is Allowed -> allowed(access.found)

        is Refusal -> {
            report(scope, request, access)
            Response(access.status).html(leaving(request).value)
        }

        is Rejected -> Response(FORBIDDEN).html(leaving(request).value)
    }

    internal fun admit(scope: Scope, request: Request): Admission {
        val access = entry.check(scope, request)
        if (access is Refusal) report(scope, request, access)
        return Admission(access.refusal(), leaving(request)) { leave ->
            entry.gate(scope, request) { admitted -> onConnect(scope, admitted) }.open(leave)
        }
    }

    private fun report(scope: Scope, request: Request, refusal: Refusal) {
        entry.rule?.let { scope.events(PageRefused(it, actor(request).reported(), key(request).reported(), refusal)) }
    }

    private fun leaving(request: Request) = Element.goToUnlessRedirecting(leaveTo(request))

    companion object {
        /**
         * With no actor, open to anyone in the tenant.
         */
        operator fun invoke(onConnect: (Scope, Admitted<Unit, Unit, Unit>) -> Subscription = { _, _ -> Subscription {} }) =
            open({ }, { }, onConnect)

        /**
         * Open to anyone in the tenant.
         */
        operator fun <Actor> invoke(
            actor: (Request) -> Actor,
            onConnect: (Scope, Admitted<Actor, Unit, Unit>) -> Subscription = { _, _ -> Subscription {} },
        ) = open(actor, { }, onConnect)

        /**
         * About a key, open to anyone in the tenant.
         */
        operator fun <Actor, Key> invoke(
            actor: (Request) -> Actor,
            key: (Request) -> Key,
            onConnect: (Scope, Admitted<Actor, Key, Unit>) -> Subscription = { _, _ -> Subscription {} },
        ) = open(actor, key, onConnect)

        /**
         * About a key, for viewers the rule allows on that key.
         */
        operator fun <Actor : Any, Key : Any, Found> invoke(
            actor: (Request) -> Actor,
            key: (Request) -> Key,
            rule: Rule<Actor, Key, Found>,
            leaveTo: (Request) -> Uri = { Uri.of("/") },
            onConnect: (Scope, Admitted<Actor, Key, Found>) -> Subscription = { _, _ -> Subscription {} },
        ) = ruled(actor, key, rule, { it }, leaveTo, onConnect)

        /**
         * About a key, for actors the rule allows, with a rule on the actor alone.
         */
        @JvmName("invokeKeyedForUnitRule")
        operator fun <Actor : Any, Key, Found> invoke(
            actor: (Request) -> Actor,
            key: (Request) -> Key,
            rule: Rule<Actor, Unit, Found>,
            leaveTo: (Request) -> Uri = { Uri.of("/") },
            onConnect: (Scope, Admitted<Actor, Key, Found>) -> Subscription = { _, _ -> Subscription {} },
        ) = ruled(actor, key, rule, { }, leaveTo, onConnect)

        /**
         * For actors the rule allows, with a rule on the actor alone.
         */
        @JvmName("invokeForUnitRule")
        operator fun <Actor : Any, Found> invoke(
            actor: (Request) -> Actor,
            rule: Rule<Actor, Unit, Found>,
            leaveTo: (Request) -> Uri = { Uri.of("/") },
            onConnect: (Scope, Admitted<Actor, Unit, Found>) -> Subscription = { _, _ -> Subscription {} },
        ) = ruled(actor, { }, rule, { }, leaveTo, onConnect)

        private fun <Actor, Key> open(
            actor: (Request) -> Actor,
            key: (Request) -> Key,
            onConnect: (Scope, Admitted<Actor, Key, Unit>) -> Subscription,
        ) = Viewing(actor, key, Entry.Anyone { Admitted(actor(it), key(it), Unit) }, onConnect) { Uri.of("/") }

        private fun <Actor : Any, Key, RuleKey : Any, Found> ruled(
            actor: (Request) -> Actor,
            key: (Request) -> Key,
            rule: Rule<Actor, RuleKey, Found>,
            ruleKey: (Key) -> RuleKey,
            leaveTo: (Request) -> Uri,
            onConnect: (Scope, Admitted<Actor, Key, Found>) -> Subscription,
        ) = Viewing(actor, key, Entry.Ruled(rule.name) { ctx, request ->
            val who = actor(request)
            val about = key(request)
            ctx.read(rule, ActorKey(who, ruleKey(about))).map { Admitted(who, about, it) }
        }, onConnect, leaveTo)
    }
}

/**
 * A viewer's stream, let in or refused.
 */
internal class Admission(val refused: Status?, val leaving: Element, val open: (leave: () -> Unit) -> Subscription)

private fun interface Gate {
    fun open(leave: () -> Unit): Subscription
}

private sealed interface Entry<Found> {
    val rule: StateName?
    val access: (StateContext<Unit>, Request) -> Access<Found>
    fun check(scope: Scope, request: Request): Access<Found>
    fun gate(scope: Scope, request: Request, connecting: (Found) -> Subscription): Gate

    class Anyone<Found>(val found: (Request) -> Found) : Entry<Found> {
        override val rule = null
        override val access = { _: StateContext<Unit>, request: Request -> Allowed(found(request)) }

        override fun check(scope: Scope, request: Request) = Allowed(found(request))

        override fun gate(scope: Scope, request: Request, connecting: (Found) -> Subscription) = Gate { connecting(found(request)) }
    }

    class Ruled<Found>(override val rule: StateName, override val access: (StateContext<Unit>, Request) -> Access<Found>) : Entry<Found> {
        override fun check(scope: Scope, request: Request) = scope.reading { ctx -> access(ctx, request) }.value

        override fun gate(scope: Scope, request: Request, connecting: (Found) -> Subscription): Gate = Guarded(scope, request, rule, access, connecting)
    }
}

/**
 * Keeps checking a viewer's access while their stream is open.
 */
private class Guarded<Found>(
    scope: Scope,
    request: Request,
    rule: StateName,
    access: (StateContext<Unit>, Request) -> Access<Found>,
    private val connecting: (Found) -> Subscription,
) : Gate {
    private val trace = Trace(scope, { presence -> scope.redraw({ scope.events(AccessWaited(rule, it)) }) { scope.snapshot(presence) { ctx -> access(ctx, request) } } }, ::check)

    @Volatile
    private var leave: () -> Unit = {}

    @Volatile
    private var current: Access<Found> = Denied

    private val refused: Status?
        get() = current.refusal()

    init {
        runCatching { check() }.onFailure { trace.close() }.getOrThrow()
    }

    override fun open(leave: () -> Unit): Subscription {
        val connected = runCatching {
            when (val allowed = current) {
                is Allowed -> connecting(allowed.found)
                else -> Subscription {}
            }
        }.onFailure { trace.close() }.getOrThrow()
        this.leave = leave
        if (refused != null) leave()
        return Subscription {
            trace.close()
            connected.close()
        }
    }

    private fun check() {
        current = trace.read()
        if (refused != null) {
            trace.close()
            leave()
        }
    }
}
