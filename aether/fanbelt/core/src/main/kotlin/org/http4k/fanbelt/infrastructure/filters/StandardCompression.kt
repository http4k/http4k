package org.http4k.fanbelt.infrastructure.filters

import org.http4k.core.Brotli
import org.http4k.core.ContentEncoding
import org.http4k.core.ContentType
import org.http4k.core.ContentType.Companion.APPLICATION_JSON
import org.http4k.core.ContentType.Companion.TEXT_EVENT_STREAM
import org.http4k.core.ContentType.Companion.TEXT_HTML
import org.http4k.core.ContentType.Companion.TEXT_PLAIN
import org.http4k.core.Gzip
import org.http4k.core.PolyFilter
import org.http4k.filter.PolyFilters
import org.http4k.filter.compressibleContentTypes

fun StandardCompression(): PolyFilter =
    PolyFilters.Compression(ContentEncoding.Brotli(), ContentEncoding.Gzip(), shouldCompress = compressible)

private val compressible = compressibleContentTypes(
    TEXT_HTML, TEXT_EVENT_STREAM, TEXT_PLAIN, APPLICATION_JSON,
    ContentType("text/css"), ContentType("text/javascript"), ContentType("image/svg+xml"),
)
