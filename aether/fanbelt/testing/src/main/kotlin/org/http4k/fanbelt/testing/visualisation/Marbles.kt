package org.http4k.fanbelt.testing.visualisation

import org.http4k.events.Event
import org.http4k.events.MetadataEvent
import org.http4k.fanbelt.events.Executed
import org.http4k.fanbelt.events.FanbeltTrace
import org.http4k.fanbelt.events.Patched
import org.http4k.fanbelt.events.Published
import org.http4k.fanbelt.events.Redrawn
import org.http4k.fanbelt.events.eventTenant
import org.http4k.fanbelt.feature.Changes
import org.http4k.fanbelt.feature.Denied
import org.http4k.fanbelt.feature.Hidden
import org.http4k.fanbelt.feature.Rejected
import org.http4k.fanbelt.testing.visualisation.Marble.Kind

data class Marble(val column: Int, val kind: Kind, val leadsTo: List<Int> = emptyList()) {
    enum class Kind(val glyph: Char, val labelled: Boolean) {
        Changes('✓', true),
        Rejected('✗', true),
        Denied('⊘', true),
        Happened('●', false),
        Dropped('○', false),
    }
}

enum class Stage { Acted, Published, Redrawn, Sent }

data class Lane(val name: String, val marbles: List<Marble>, val stage: Stage, val tenant: String = "")

data class Timeline(val lanes: List<Lane>, val columns: Int) {
    val labelWidth = lanes.maxOfOrNull { it.name.length } ?: 0

    companion object {
        fun of(events: List<Event>, aliases: Map<String, String> = emptyMap()): Timeline {
            val traces = events
                .mapNotNull { event -> ((if (event is MetadataEvent) event.event else event) as? FanbeltTrace)?.to(event.tenant) }
                .mapIndexed { column, (trace, tenant) -> Traced(column, trace, tenant) }
            val longestFirst = aliases.entries.sortedByDescending { it.key.length }
            val named = { text: Any? -> longestFirst.fold(text.toString()) { name, (from, to) -> name.replace(from, to) } }
            val lanes = traces
                .sortedBy { it.trace.stage }
                .groupBy { named(it.trace.lane + it.tenant) }
                .map { (name, traced) -> Lane(name, traced.map { Marble(it.column, it.trace.kind, it.leadsTo(traces, named)) }, traced.first().trace.stage, traced.first().tenantName) }
            return Timeline(lanes, traces.size)
        }
    }
}

private data class Traced(val column: Int, val trace: FanbeltTrace, val tenant: String) {
    val tenantName = tenant.removePrefix(" @")

    fun leadsTo(traces: List<Traced>, named: (Any?) -> String): List<Int> {
        val later = traces.drop(column + 1).filter { it.tenant == tenant }
        val round = later.takeWhile { it.trace !is Executed }
        return when (trace) {
            is Executed -> (trace.outcome as? Changes)?.topics.orEmpty()
                .mapNotNull { topic -> later.firstOrNull { (it.trace as? Published)?.topic == topic }?.column }

            is Published -> round.filter { it.trace is Redrawn }.map { it.column }

            is Redrawn -> if (!trace.changed) {
                emptyList()
            } else {
                val patches = round.filter { (it.trace as? Patched)?.region == trace.region }
                val forTheKey = patches.filter { named((it.trace as Patched).actor) == named(trace.key) }
                forTheKey.ifEmpty { patches }.map { it.column }
            }

            is Patched -> emptyList()
        }
    }
}

private val Event.tenant: String
    get() {
        val tenant = eventTenant(this) ?: return ""
        return " @$tenant"
    }

private val FanbeltTrace.stage
    get() = when (this) {
        is Executed -> Stage.Acted
        is Published -> Stage.Published
        is Redrawn -> Stage.Redrawn
        is Patched -> Stage.Sent
    }

private val FanbeltTrace.lane
    get() = when (this) {
        is Executed -> "$actor $operation"
        is Published -> topic.value
        is Redrawn -> if (key == null) "#$region" else "#$region($key)"
        is Patched -> "${actor ?: "browser"} #$region"
    }

private val FanbeltTrace.kind
    get() = when (this) {
        is Executed -> when (outcome) {
            is Changes -> Kind.Changes
            is Rejected -> Kind.Rejected
            Denied, Hidden -> Kind.Denied
        }

        is Published -> Kind.Happened

        is Redrawn -> if (changed) Kind.Happened else Kind.Dropped

        is Patched -> if (sent) Kind.Happened else Kind.Dropped
    }
