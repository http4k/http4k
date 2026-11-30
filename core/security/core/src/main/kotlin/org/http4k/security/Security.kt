package org.http4k.security

import org.http4k.core.Filter
import org.http4k.core.NoOp
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.OK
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

data class AndSecurity(internal val all: List<Security>) : Security, Iterable<Security> {
    override fun iterator() = all.iterator()

    override val filter = all.fold(Filter.NoOp) { acc, next -> acc.then(next.filter) }
}

fun Security.or(that: Security): Security = when (this) {
    is OrSecurity -> OrSecurity(this + that)
    else -> OrSecurity(listOf(this) + that)
}

data class OrSecurity(private val all: List<Security>) : Security, Iterable<Security> {
    override fun iterator() = all.iterator()

    override val filter = Filter { next ->
        { request ->
            val attempts = all.map { lazy { it.filter.captureRequest(request) } }
            attempts.firstOrNull { it.value.let { (passed, response) -> passed != null || response.status != UNAUTHORIZED } }
                ?.value?.let { (passed, response) -> passed?.let(next) ?: response }
                ?: attempts.firstOrNull()?.value?.second
                ?: Response(UNAUTHORIZED)
        }
    }
}

private fun Filter.captureRequest(request: Request): Pair<Request?, Response> {
    var passed: Request? = null
    val response = then { passed = it; Response(OK) }(request)
    return passed to response
}
