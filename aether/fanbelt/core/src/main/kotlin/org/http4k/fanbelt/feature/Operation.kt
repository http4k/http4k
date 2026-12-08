package org.http4k.fanbelt.feature

import org.http4k.fanbelt.events.reported
import org.http4k.fanbelt.state.StateName
import org.http4k.fanbelt.state.Tracker

/**
 * An action declared on a feature, run in one write transaction.
 */
class Operation<Actor, Input, Result : Any> internal constructor(
    internal val name: OperationName,
    internal val key: (Input) -> Any?,
    internal val decide: (Tracker, Actor, Input) -> Outcome<Result>,
)

internal fun <Actor : Any, Key : Any, Found> Rule<Actor, Key, Found>.found(tracker: Tracker, actorKey: ActorKey<Actor, Key>): Found =
    when (val access = read(tracker, actorKey)) {
        is Allowed -> access.found
        is Rejected -> throw Refused(access)
        Denied -> throw Refused(Denied, name, actorKey.key.reported())
        Hidden -> throw Refused(Hidden, name, actorKey.key.reported())
    }

internal class Refused(val outcome: Outcome<Nothing>, val rule: StateName? = null, val key: Any? = null) :
    RuntimeException(null, null, false, false)
