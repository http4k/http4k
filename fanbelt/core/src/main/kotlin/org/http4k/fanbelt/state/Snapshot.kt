package org.http4k.fanbelt.state

import org.http4k.fanbelt.bus.Topic
import org.http4k.fanbelt.tenancy.Scope
import java.time.Instant

/**
 * A value read from states, with the topics it read.
 */
class Snapshot<R> internal constructor(val value: R, val topics: Set<Topic>, internal val presence: Set<Topic>, val staleAt: Instant?)

internal fun <R> Scope.snapshot(prefetch: Set<Topic>, block: (StateContext<Unit>) -> R): Snapshot<R> {
    val memo = PresenceMemo(presence, prefetch)
    val (result, tracker) = tables { tables ->
        val tracker = Tracker(tenant, tables, memo, runtime.clock.instant())
        block(StateContext(tracker, Unit)) to tracker
    }
    return Snapshot(result, tracker.topics, tracker.presence, tracker.staleAt)
}
