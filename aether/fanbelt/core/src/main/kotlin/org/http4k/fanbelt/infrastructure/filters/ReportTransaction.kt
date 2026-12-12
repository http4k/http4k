package org.http4k.fanbelt.infrastructure.filters

import org.http4k.core.PolyFilter
import org.http4k.events.HttpEvent
import org.http4k.events.SseEvent
import org.http4k.events.WsEvent
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.filter.PolyFilters

fun ReportTransaction(infra: AppInfra): PolyFilter = PolyFilters.ReportTransaction(
    infra.runtime.clock,
    recordHttpFn = { infra.runtime.events(HttpEvent.Incoming(it)) },
    recordSseFn = { infra.runtime.events(SseEvent.Incoming(it)) },
    recordWsFn = { infra.runtime.events(WsEvent.Incoming(it)) },
)
