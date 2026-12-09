package org.http4k.datastar

import dev.forkhandles.values.NonBlankStringValueFactory
import dev.forkhandles.values.StringValue
import org.http4k.core.Uri

/**
 * Represents a HTML Fragment for Datastar SSE transport
 */
class Element private constructor(value: String) : StringValue(value) {
    companion object : NonBlankStringValueFactory<Element>(::Element)
}

/**
 * A script that moves the browser to the location. Datastar posts with fetch, which follows a redirect
 * without moving the page, so this is how a handler answers with one.
 */
fun Element.Companion.goTo(location: Uri, id: String? = null) =
    script(id, "$REDIRECTING = true; window.location.assign(${location.toString().asScriptString()})")

/**
 * A script that moves the browser to the location, unless a [goTo] is already moving it.
 */
fun Element.Companion.goToUnlessRedirecting(location: Uri, id: String? = null) =
    script(id, "$REDIRECTING || window.location.assign(${location.toString().asScriptString()})")

private const val REDIRECTING = "window.datastarRedirecting"

private fun script(id: String?, body: String) =
    Element.of("""<script${id?.let { " id=\"$it\"" }.orEmpty()}>$body</script>""")

/**
 * This string as a quoted JavaScript string, safe to put inside a script element: it can't end its quotes or the script.
 */
fun String.asScriptString() = "\"" + replace("\\", "\\\\")
    .replace("\"", "\\\"")
    .replace("\n", "\\n")
    .replace("\r", "\\r")
    .replace("</", "<\\/") + "\""
