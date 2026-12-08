package org.http4k.fanbelt.state

import org.http4k.fanbelt.bus.Topic
import org.http4k.fanbelt.infrastructure.childSpan
import org.http4k.fanbelt.tenancy.Scope
import java.time.Instant

/**
 * A value read from states, with the topics it read.
 */
class Snapshot<R> internal constructor(val value: R, val topics: Set<Topic>, internal val presence: Set<Topic>, val staleAt: Instant?)

internal fun <R> Scope.snapshot(prefetch: Set<Topic>, state: StateName? = null, block: (StateContext<Unit>) -> R): Snapshot<R> =
    runtime.childSpan(listOfNotNull("read", state?.value).joinToString(" "), *listOfNotNull("fanbelt.tenant" to tenant.value, state?.let { "fanbelt.state" to it.value }).toTypedArray()) {
        val (result, tracker) = tables { tables ->
            val tracker = Tracker(tenant, tables, PresenceMemo(presence, prefetch), runtime.clock.instant())
            block(StateContext(tracker, Unit)) to tracker
        }
        Snapshot(result, tracker.topics, tracker.presence, tracker.staleAt)
    }
