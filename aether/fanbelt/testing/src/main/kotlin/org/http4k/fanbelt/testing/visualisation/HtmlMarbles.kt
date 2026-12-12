package org.http4k.fanbelt.testing.visualisation

import org.http4k.fanbelt.testing.visualisation.Marble.Kind
import org.http4k.tracing.TraceRender
import java.util.Locale

/**
 * Renders a marble timeline as an HTML page: lanes grouped by stage, with a line from each marble to what it led to.
 */
object HtmlMarbles : MarbleRenderer {
    override fun render(name: String, timeline: Timeline): TraceRender {
        val title = name.escaped()
        val labels = timeline.labelWidth * CHAR + 40
        val width = labels + (timeline.columns + 1) * COLUMN
        val bands = bandsOf(timeline)
        val height = bands.lastOrNull()?.bottom?.plus(PAD) ?: PAD
        val rows = bands.flatMap { it.lanes }
        val tenants = timeline.lanes.map { it.tenant }.distinct()
        val colourOf = { lane: Lane -> if (tenants.size > 1) "tenant${tenants.indexOf(lane.tenant) % TENANT_COLOURS}" else "happened" }
        val placed = rows
            .flatMap { (lane, y) -> lane.marbles.map { it.column to Placed(labels + (it.column + 1) * COLUMN, y, colourOf(lane)) } }
            .toMap()
        val marbles = rows.flatMap { (lane, _) -> lane.marbles }

        val svg = listOf(
            bands.map { band(it, width) },
            rows.map { (lane, y) -> lane(lane, labels, width, y) },
            marbles.flatMap { marble -> marble.leadsTo.mapNotNull { to -> placed[to]?.let { link(placed.getValue(marble.column), it, to) } } },
            marbles.map { marble(it, placed.getValue(it.column)) },
        ).flatten().joinToString("\n")

        return TraceRender(
            name, "HTML", """<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<title>$title</title>
<style>
:root { --ink: #1d1d1f; --line: #dcdce2; --band: #f6f6f8; --page: #ffffff; --hollow: #8a8a94; --changes: #2f9e44; --rejected: #e03131; --denied: #9c36b5; --happened: #f08c00; --tenant0: #f08c00; --tenant1: #1c7ed6; --tenant2: #0ca678; --tenant3: #ae3ec9; }
@media (prefers-color-scheme: dark) { :root { --ink: #ececf1; --line: #3a3a42; --band: #222228; --page: #18181b; --hollow: #9a9aa4; --changes: #40c057; --rejected: #fa5252; --denied: #cc5de8; --happened: #ffa94d; --tenant0: #ffa94d; --tenant1: #4dabf7; --tenant2: #38d9a9; --tenant3: #da77f2; } }
body { background: var(--page); color: var(--ink); font: 14px system-ui, sans-serif; margin: 24px; }
h1 { font-size: 18px; font-weight: 600; margin: 0 0 16px; }
.band { fill: var(--band); }
.stage { fill: var(--ink); font-size: 12px; font-weight: 600; letter-spacing: .08em; text-transform: uppercase; }
.name { fill: var(--ink); font: 13px ui-monospace, Menlo, monospace; }
.lane { stroke: var(--line); stroke-width: 1.5; }
.link { fill: none; stroke-width: 2; stroke-linecap: round; opacity: .8; animation: draw .3s ease-out both; }
.marble { animation: pop .3s cubic-bezier(.3, 1.6, .5, 1) both; transform-box: fill-box; transform-origin: center; }
.glyph { fill: #ffffff; font-size: 13px; font-weight: 700; text-anchor: middle; dominant-baseline: central; }
.changes { fill: var(--changes); }
.rejected { fill: var(--rejected); }
.denied { fill: var(--denied); }
.dropped { fill: var(--page); stroke: var(--hollow); stroke-width: 2; }
${(0 until TENANT_COLOURS).joinToString("\n") { "circle.tenant$it { fill: var(--tenant$it); } .link.tenant$it { stroke: var(--tenant$it); }" }}
circle.happened { fill: var(--happened); } .link.happened { stroke: var(--happened); }
@keyframes pop { from { transform: scale(0); } to { transform: scale(1); } }
@keyframes draw { from { stroke-dashoffset: 1; } to { stroke-dashoffset: 0; } }
@media (prefers-reduced-motion: reduce) { .link, .marble { animation: none; } }
</style>
</head>
<body>
<h1>$title</h1>
<svg width="$width" height="$height" viewBox="0 0 $width $height" role="img" aria-label="$title">
$svg
</svg>
</body>
</html>
"""
        )
    }

    private data class Band(val stage: Stage, val top: Int, val lanes: List<Pair<Lane, Int>>) {
        val bottom = (lanes.lastOrNull()?.second ?: top) + ROW / 2 + 6
    }

    private data class Placed(val x: Int, val y: Int, val colour: String)

    private fun bandsOf(timeline: Timeline) = Stage.entries
        .map { stage -> stage to timeline.lanes.filter { it.stage == stage } }
        .filter { (_, lanes) -> lanes.isNotEmpty() }
        .fold(emptyList<Band>()) { bands, (stage, lanes) ->
            val top = bands.lastOrNull()?.bottom?.plus(GAP) ?: 0
            bands + Band(stage, top, lanes.mapIndexed { row, lane -> lane to top + HEAD + row * ROW + ROW / 2 })
        }

    private fun band(band: Band, width: Int) =
        """<rect class="band" x="0" y="${band.top}" width="$width" height="${band.bottom - band.top}" rx="10"/>""" +
            """<text class="stage" x="14" y="${band.top + HEAD / 2 + 2}" dominant-baseline="central">${band.stage.name}</text>"""

    private fun lane(lane: Lane, labels: Int, width: Int, y: Int) =
        """<text class="name" x="14" y="$y" dominant-baseline="central">${lane.name.escaped()}</text>""" +
            """<line class="lane" x1="${labels - 10}" y1="$y" x2="${width - 10}" y2="$y"/>"""

    private fun link(from: Placed, to: Placed, column: Int): String {
        val bend = minOf(BEND, to.x - from.x - RADIUS - 4)
        val path = "M ${from.x} ${from.y + RADIUS + 2} V ${to.y - bend} Q ${from.x} ${to.y} ${from.x + bend} ${to.y} H ${to.x - RADIUS - 3}"
        return """<path class="link ${from.colour}" d="$path" pathLength="1" stroke-dasharray="1" style="animation-delay: ${seconds(delay(column) - DRAW)}"/>"""
    }

    private fun marble(marble: Marble, at: Placed): String {
        val kind = if (marble.kind == Kind.Happened) at.colour else marble.kind.name.lowercase()
        val circle = """<circle class="$kind" cx="${at.x}" cy="${at.y}" r="$RADIUS"/>"""
        val glyph = if (marble.kind.labelled) """<text class="glyph" x="${at.x}" y="${at.y}">${marble.kind.glyph}</text>""" else ""
        return """<g class="marble" style="animation-delay: ${seconds(delay(marble.column))}">$circle$glyph</g>"""
    }

    private fun delay(column: Int) = START + column * STEP

    private fun seconds(value: Double) = "%.2fs".format(Locale.ROOT, value)

    private fun String.escaped() = replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private const val ROW = 40
    private const val HEAD = 34
    private const val GAP = 10
    private const val PAD = 4
    private const val COLUMN = 40
    private const val RADIUS = 12
    private const val BEND = 14
    private const val CHAR = 8
    private const val TENANT_COLOURS = 4
    private const val START = 0.3
    private const val STEP = 0.25
    private const val DRAW = 0.25
}
