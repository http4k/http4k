package org.http4k.fanbelt.feature

import org.http4k.events.Event
import org.http4k.fanbelt.state.StateName

data class OperationRefused(val operation: OperationName, val actor: Any?, val key: Any?, val rule: StateName, val refusal: Refusal) : Event

data class VisitRefused(val visit: VisitName, val actor: Any?, val key: Any?, val rule: StateName, val refusal: Refusal) : Event

data class ReadRefused(val rule: StateName, val actor: Any?, val key: Any?, val refusal: Refusal) : Event
