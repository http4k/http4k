package org.http4k.fanbelt.job

import io.opentelemetry.api.trace.Span
import io.opentelemetry.api.trace.SpanContext
import io.opentelemetry.api.trace.TraceFlags
import io.opentelemetry.api.trace.TraceState
import io.opentelemetry.context.Context

/**
 * The trace of the request that named a job, kept with its row so the job runs in that trace on any node.
 */
data class JobTrace(val traceId: String, val spanId: String, val sampled: Boolean) {
    internal fun parent(): Context = Context.root().with(
        Span.wrap(
            SpanContext.createFromRemoteParent(traceId, spanId, if (sampled) TraceFlags.getSampled() else TraceFlags.getDefault(), TraceState.getDefault())
        )
    )

    companion object {
        internal fun current() = Span.current().spanContext.takeIf(SpanContext::isValid)
            ?.let { JobTrace(it.traceId, it.spanId, it.isSampled) }
    }
}
