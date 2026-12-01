package org.http4k.security

import org.http4k.core.Filter
import org.http4k.core.HttpHandler
import org.http4k.core.NoOp
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.UNAUTHORIZED
import org.http4k.core.then

/**
 * Endpoint security. Provides filter to be applied to endpoints for all requests.
 */
interface Security {
    val filter: Filter

    companion object {
        val None: Security? = null
    }
}

fun Security.and(that: Security): Security = when (this) {
    is AndSecurity -> AndSecurity(this + that)
    else -> AndSecurity(listOf(this) + that)
}

/**
 * Passes only if all of the securities pass, trying each in order and stopping at the first that denies the request.
 * Order matters: the response of the first security that denies the request is returned.
 */
data class AndSecurity(internal val all: List<Security>) : Security, Iterable<Security> {
    override fun iterator() = all.iterator()

    override val filter = all.fold(Filter.NoOp) { acc, next -> acc.then(next.filter) }
}

fun Security.or(that: Security): Security = when (this) {
    is OrSecurity -> OrSecurity(this + that)
    else -> OrSecurity(listOf(this) + that)
}

/**
 * Passes if any of the securities passes, trying each in order and calling the handler at most once.
 * Order matters: when all securities deny the request, the response of the first one is returned.
 */
data class OrSecurity(private val all: List<Security>) : Security, Iterable<Security> {
    override fun iterator() = all.iterator()

    override val filter = Filter { next ->
        { request ->
            val attempts = all.map { lazy { it.filter.attempt(next, request) } }
            attempts.firstOrNull { it.value.let { (accepted, response) -> accepted || response.status != UNAUTHORIZED } }
                ?.value?.second
                ?: attempts.firstOrNull()?.value?.second
                ?: Response(UNAUTHORIZED)
        }
    }
}

private fun Filter.attempt(next: HttpHandler, request: Request): Pair<Boolean, Response> {
    var accepted = false
    val response = then { accepted = true; next(it) }(request)
    return accepted to response
}
