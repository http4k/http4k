package org.http4k.fanbelt.page

import org.http4k.fanbelt.bus.Subscription
import org.http4k.fanbelt.state.State
import org.http4k.fanbelt.state.snapshot
import org.http4k.fanbelt.tenancy.Scope

/**
 * Watches a stream's tenant, and calls gone once its record is deleted.
 */
internal class Existence(scope: Scope, record: State<Unit, *>, private val gone: () -> Unit) : Subscription {
    private val trace = Trace(scope, { presence -> scope.snapshot(presence) { ctx -> ctx.read(record) != null } }, ::check)

    init {
        check()
    }

    override fun close() {
        trace.close()
    }

    private fun check() {
        if (runCatching(trace::read).getOrDefault(true)) return
        trace.close()
        gone()
    }
}
