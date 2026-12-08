package org.http4k.fanbelt.infrastructure

import io.opentelemetry.api.trace.Span
import io.opentelemetry.api.trace.StatusCode.ERROR

/**
 * Runs the block in a span of Fanbelt's own, under the current span.
 */
internal fun <T> AppRuntime.childSpan(name: String, vararg attributes: Pair<String, String>, block: (Span) -> T): T {
    if (!Span.current().spanContext.isValid) return block(Span.getInvalid())
    val span = openTelemetry.getTracer(INSTRUMENTATION_NAME).spanBuilder(name)
        .apply { attributes.forEach { (key, value) -> setAttribute(key, value) } }
        .startSpan()
    return try {
        span.makeCurrent().use { block(span) }
    } catch (failure: Throwable) {
        span.recordException(failure).setStatus(ERROR)
        throw failure
    } finally {
        span.end()
    }
}
