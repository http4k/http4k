package org.http4k.fanbelt.infrastructure.filters

import org.http4k.core.PolyFilter
import org.http4k.core.Response
import org.http4k.core.Status.Companion.INTERNAL_SERVER_ERROR
import org.http4k.fanbelt.events.RequestFailed
import org.http4k.fanbelt.events.StreamFailed
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.filter.PolyFilters
import org.http4k.sse.SseResponse

/**
 * Reports anything a request or stream throws, and answers 500.
 */
fun ReportFailures(infra: AppInfra): PolyFilter = PolyFilters.CatchAll(
    onErrorHttp = {
        infra.runtime.events(RequestFailed(it))
        Response(INTERNAL_SERVER_ERROR)
    },
    onErrorSse = {
        infra.runtime.events(StreamFailed(it))
        SseResponse(INTERNAL_SERVER_ERROR) { sse -> sse.close() }
    },
)
