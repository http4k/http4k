package org.http4k.fanbelt.page

import org.http4k.core.Uri
import org.http4k.datastar.Element
import org.http4k.datastar.asScriptString

private const val ACTION_REDIRECT = "window.fanbeltActionRedirect"

internal fun actionGoTo(location: Uri) = Element.of(
    "<script>$ACTION_REDIRECT = true; window.location.assign(${location.toString().asScriptString()})</script>"
)

internal fun pageGoTo(location: Uri) = Element.of(
    "<script>if (!$ACTION_REDIRECT) window.location.assign(${location.toString().asScriptString()})</script>"
)
