package org.http4k.fanbelt.infrastructure

import org.http4k.core.ContentType.Companion.TEXT_HTML
import org.http4k.core.Filter
import org.http4k.core.Response
import org.http4k.lens.contentType

/**
 * In dev, outlines each element of a page that a push changes, and counts the pushes.
 */
internal val DebugPanel = Filter { next -> { next(it).withPanel() } }

private fun Response.withPanel() = if (isPage()) {
    bodyString().let { html ->
        val end = html.lastIndexOf("</body>").takeIf { it >= 0 } ?: html.length
        removeHeader("content-length").body(html.replaceRange(end, end, Panel.script))
    }
} else {
    this
}

private fun Response.isPage() = header("content-encoding") == null && contentType()?.equalsIgnoringDirectives(TEXT_HTML) == true

private object Panel {
    val script = "<script>" + javaClass.getResource("debug-panel.js")!!.readText() + "</script>"
}
