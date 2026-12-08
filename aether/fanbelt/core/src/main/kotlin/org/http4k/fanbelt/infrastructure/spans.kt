package org.http4k.fanbelt.infrastructure

import io.opentelemetry.api.trace.Span
import io.opentelemetry.api.trace.StatusCode.ERROR
import io.opentelemetry.context.Context

/**
 * Runs the block in a span of Fanbelt's own, under the current span.
 */
internal fun <T> AppRuntime.childSpan(name: String, vararg attributes: Pair<String, String>, block: (Span) -> T): T =
    if (Span.current().spanContext.isValid) span(name, Context.current(), *attributes, block = block) else block(Span.getInvalid())

internal fun <T> AppRuntime.span(name: String, parent: Context, vararg attributes: Pair<String, String>, block: (Span) -> T): T {
    val span = openTelemetry.getTracer(INSTRUMENTATION_NAME).spanBuilder(name)
        .setParent(parent)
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
