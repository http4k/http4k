package org.http4k.fanbelt.infrastructure.filters

import org.http4k.core.ContentType.Companion.TEXT_HTML
import org.http4k.core.NoOp
import org.http4k.core.PolyFilter
import org.http4k.core.Response
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.lens.contentType

/**
 * In dev, outlines each element of a page that a push changes, and counts the pushes.
 */
fun DebugPanel(infra: AppInfra): PolyFilter = when {
    infra.dev -> PolyFilter { next -> next.copy(http = next.http?.let { http -> { http(it).withPanel() } }) }
    else -> PolyFilter.NoOp
}

private fun Response.withPanel() = when {
    isPage() ->
        bodyString().let { html ->
            val end = html.lastIndexOf("</body>").takeIf { it >= 0 } ?: html.length
            removeHeader("content-length").body(html.replaceRange(end, end, Panel.script))
        }

    else -> this
}

private fun Response.isPage() =
    header("content-encoding") == null && contentType()?.equalsIgnoringDirectives(TEXT_HTML) == true

private object Panel {
    val script = "<script>" + javaClass.getResource("debug-panel.js")!!.readText() + "</script>"
}

