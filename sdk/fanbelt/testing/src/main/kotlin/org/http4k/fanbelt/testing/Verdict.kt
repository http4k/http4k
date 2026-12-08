package org.http4k.fanbelt.testing

import com.natpryce.hamkrest.Matcher
import com.natpryce.hamkrest.anyOf
import com.natpryce.hamkrest.equalTo
import org.http4k.core.Status.Companion.FORBIDDEN
import org.http4k.core.Status.Companion.NOT_FOUND
import org.http4k.fanbelt.feature.Changes
import org.http4k.fanbelt.feature.Outcome
import org.http4k.fanbelt.testing.Verdict.Accepted
import org.http4k.fanbelt.testing.Verdict.Denied
import org.http4k.fanbelt.testing.Verdict.Hidden
import org.http4k.fanbelt.testing.Verdict.Rejected
import org.http4k.fanbelt.feature.Denied as OutcomeDenied
import org.http4k.fanbelt.feature.Hidden as OutcomeHidden
import org.http4k.fanbelt.feature.Rejected as OutcomeRejected

/**
 * How an action turned out, as a test sees it.
 */
sealed interface Verdict {
    data object Accepted : Verdict
    data class Rejected(val reasons: Set<String>) : Verdict {
        constructor(vararg reasons: String) : this(reasons.toSet())
    }

    data object Denied : Verdict

    data object Hidden : Verdict

    data object Unavailable : Verdict
}

internal fun refusedBy(status: Int): Verdict? = when (status) {
    FORBIDDEN.code -> Denied
    NOT_FOUND.code -> Hidden
    else -> null
}

internal fun shownAs(texts: List<String>): Verdict {
    val shown = shown(texts)
    return if (shown.isEmpty()) Accepted else Rejected(shown)
}

internal fun shown(texts: List<String>) = texts.filter { it.isNotBlank() }.toSet()

fun refusedAs(refusal: Verdict): Matcher<Verdict> = anyOf(equalTo(refusal), equalTo(Verdict.Unavailable))

fun Outcome<*>.asVerdict(): Verdict = when (this) {
    is Changes -> Accepted
    is OutcomeRejected -> Rejected(errors.values.toSet())
    OutcomeDenied -> Denied
    OutcomeHidden -> Hidden
}
