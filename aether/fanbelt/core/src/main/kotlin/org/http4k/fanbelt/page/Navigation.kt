package org.http4k.fanbelt.page

import org.http4k.core.Uri
import org.http4k.datastar.Element

private const val ACTION_REDIRECT = "window.fanbeltActionRedirect"

internal fun actionGoTo(location: Uri) = Element.of(
    "<script>$ACTION_REDIRECT = true; window.location.assign(${location.toString().asScriptString()})</script>"
)

internal fun pageGoTo(location: Uri) = Element.of(
    "<script>if (!$ACTION_REDIRECT) window.location.assign(${location.toString().asScriptString()})</script>"
)

private fun String.asScriptString() = buildString { append("\"") } + replace("\\", "\\\\")
    .replace("\"", "\\\"")
    .replace("\n", "\\n")
    .replace("\r", "\\r")
    .replace("</", "<\\/") + "\""
