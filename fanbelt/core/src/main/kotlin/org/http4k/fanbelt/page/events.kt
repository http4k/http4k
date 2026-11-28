package org.http4k.fanbelt.page

import org.http4k.events.Event
import org.http4k.fanbelt.events.FanbeltFailure
import org.http4k.fanbelt.feature.Refusal
import org.http4k.fanbelt.state.StateName
import java.time.Duration

data class RedrawFailed(val region: RegionId, override val cause: Throwable) : FanbeltFailure

data class RedrawWaited(val region: RegionId, val waited: Duration) : Event

data class AccessWaited(val rule: StateName, val waited: Duration) : Event

data class PageRefused(val rule: StateName, val actor: Any?, val key: Any?, val refusal: Refusal) : Event
