package org.http4k.filter

import org.http4k.base64Encode
import org.http4k.core.ContentEncoding
import org.http4k.core.ContentEncodingName
import org.http4k.core.ContentType
import org.http4k.core.Exactly
import org.http4k.core.Filter
import org.http4k.core.HttpHandler
import org.http4k.core.HttpTransaction
import org.http4k.core.Method
import org.http4k.core.PriorityList
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.SimpleRange
import org.http4k.core.Status
import org.http4k.core.Weighted
import org.http4k.core.preferredEncoding
import org.http4k.core.with
import org.http4k.filter.GzipCompressionMode.Memory
import org.http4k.lens.ACCEPT_ENCODING
import org.http4k.lens.Header
import java.security.MessageDigest
import java.time.Clock
import java.time.Duration
import java.time.Instant

object ResponseFilters {

    /**
     * Intercept the response after it is sent to the next service.
     */
    object Tap {
        operator fun invoke(fn: (Response) -> Unit) = Filter { next ->
            {
                next(it).let {
                    fn(it)
                    it
                }
            }
        }
    }

    /**
     * General reporting Filter for an ReportHttpTransaction. Pass an optional HttpTransactionLabeler to
     * create custom labels.
     * This is useful for logging metrics. Note that the passed function blocks the response from completing.
     */
    object ReportHttpTransaction {
        operator fun invoke(
            clock: Clock = Clock.systemUTC(),
            transactionLabeler: HttpTransactionLabeler = { it },
            recordFn: (HttpTransaction) -> Unit
        ) = invoke(clock::instant, transactionLabeler, recordFn)

        operator fun invoke(
            timeSource: () -> Instant,
            transactionLabeler: HttpTransactionLabeler = { it },
            recordFn: (HttpTransaction) -> Unit
        ): Filter = Filter { next ->
            { request ->
                timeSource().let { start ->
                    next(request).apply {
                        recordFn(transactionLabeler(HttpTransaction(
                            request = request,
                            response = this,
                            start = start,
                            duration = Duration.between(start, timeSource())
                        )))
                    }
                }
            }
        }
    }

    /**
     * Report the latency on a particular route to a callback function.
     * This is useful for logging metrics. Note that the passed function blocks the response from completing.
     */
    object ReportRouteLatency {
        operator fun invoke(clock: Clock = Clock.systemUTC(), recordFn: (String, Duration) -> Unit) =
            invoke(clock::instant, recordFn)

        operator fun invoke(timeSource: () -> Instant, recordFn: (String, Duration) -> Unit): Filter =
            ReportHttpTransaction(timeSource) { tx ->
                recordFn(
                    "${tx.request.method}.${tx.routingGroup.replace('.', '_').replace(':', '.').replace('/', '_')}" +
                        ".${tx.response.status.code / 100}xx" +
                        ".${tx.response.status.code}", tx.duration
                )
            }
    }

    /**
     * GZipping of the response where the content-type (sans-charset) matches an allowed list of compressible types.
     */
    @Deprecated(
        USE_COMPRESSION_FILTERS_WITH_GUARD,
        ReplaceWith(
            "ResponseFilters.Compression(ContentEncoding.Gzip(), shouldCompress = compressibleContentTypes(*compressibleContentTypes.toTypedArray()))",
            "org.http4k.core.ContentEncoding",
            "org.http4k.core.Gzip",
            "org.http4k.filter.compressibleContentTypes"
        )
    )
    class GZipContentTypes(
        compressibleContentTypes: Set<ContentType>,
        private val compressionMode: GzipCompressionMode = Memory()
    ) : Filter {
        private val compressibleMimeTypes = compressibleContentTypes
            .map { it.value }
            .map { it.split(";").first() }

        override fun invoke(next: HttpHandler): HttpHandler = { request ->
            next(request).let {
                if (requestAcceptsGzip(request) && isCompressible(it)) {
                    compressionMode.compress(it.body).apply(it)
                } else {
                    it
                }
            }
        }

        private fun isCompressible(it: Response) =
            compressibleMimeTypes.contains(mimeTypeOf(it))

        private fun mimeTypeOf(it: Response) =
            (it.header("content-type") ?: "").split(";").first().trim()

        private fun requestAcceptsGzip(it: Request) =
            (it.header("accept-encoding") ?: "").contains("gzip", true)
    }

    /**
     * Basic GZipping of Response.
     */
    object GZip {
        @Deprecated(
            USE_COMPRESSION_FILTERS,
            ReplaceWith(
                "ResponseFilters.Compression(ContentEncoding.Gzip())",
                "org.http4k.core.ContentEncoding",
                "org.http4k.core.Gzip"
            )
        )
        operator fun invoke(compressionMode: GzipCompressionMode = Memory()) = Filter { next ->
            { request ->
                next(request).let {
                    if ((request.header("accept-encoding") ?: "").contains("gzip", true)) {
                        compressionMode.compress(it.body).apply(it)
                    } else {
                        it
                    }
                }
            }
        }
    }

    /**
     * Compresses the Response with the best of the given encodings acceptable to the client (by "accept-encoding"),
     * preferring the order given when the client expresses no preference.
     */
    object Compression {
        operator fun invoke(
            vararg encodings: ContentEncoding,
            shouldCompress: (Response) -> Boolean = { true }
        ): Filter {
            val offered = encodings.toList()
            return Filter { next ->
                { request ->
                    val response = next(request)
                    response.takeIf { it.header("content-encoding") == null }
                        ?.let { request.preferredEncoding(offered) }
                        ?.takeIf { shouldCompress(response) }
                        ?.encoded(response.body)
                        ?.takeIf { it.contentEncoding != null }
                        ?.let { it.apply(response).header("vary", Header.ACCEPT_ENCODING.meta.name) }
                        ?: response
                }
            }
        }
    }

    /**
     * Client-side: asks for the given encodings (by "accept-encoding"), and decompresses a Response whose
     * "content-encoding" matches one of them.
     */
    object Decompression {
        operator fun invoke(
            vararg encodings: ContentEncoding,
            maxDecompressedSize: Long = MAX_DECOMPRESSED_SIZE.toLong()
        ): Filter {
            val accepted = PriorityList<SimpleRange<ContentEncodingName>>(encodings.map { Weighted(Exactly(it.name), 1.0) })
            return Filter { next ->
                { request ->
                    next(request.with(Header.ACCEPT_ENCODING of accepted))
                        .let { it.decodedWith(encodings, maxDecompressedSize) ?: it }
                }
            }
        }
    }

    /**
     * Basic UnGZipping of Response.
     */
    object GunZip {
        @Deprecated(
            USE_COMPRESSION_FILTERS,
            ReplaceWith(
                "ResponseFilters.Decompression(ContentEncoding.Gzip(), maxDecompressedSize)",
                "org.http4k.core.ContentEncoding",
                "org.http4k.core.Gzip"
            )
        )
        operator fun invoke(
            compressionMode: GzipCompressionMode = Memory(),
            maxDecompressedSize: Long = MAX_DECOMPRESSED_SIZE.toLong()
        ) = Filter { next ->
            { request ->
                next(request.header("accept-encoding", "gzip")).let { response ->
                    response.header("content-encoding")
                        ?.let { if (it.contains("gzip")) it else null }
                        ?.let { response.body(compressionMode.decompress(response.body, maxDecompressedSize)) } ?: response
                }
            }
        }
    }

    /**
     * Some platforms deliver bodies as Base64 encoded strings.
     */
    fun Base64EncodeBody() = Filter { next ->
        { next(it).run { body(body.payload.base64Encode()) } }
    }

    class EtagSupport : Filter {
        private val sha256 = ThreadLocal.withInitial {
            MessageDigest.getInstance("SHA-256")
        }

        override fun invoke(next: HttpHandler): HttpHandler = { request ->
            next(request).let { response ->
                if (request.method == Method.GET && response.status == Status.OK) {
                    checkEtag(request, response)
                } else {
                    response
                }
            }
        }

        private fun checkEtag(request: Request, response: Response): Response {
            val upstreamEtag = response.header("etag")
            return if (upstreamEtag == null && isStreamingResponse(response)) {
                response
            } else {
                val etag = upstreamEtag ?: generateStrongEtag(response.body.payload.array())
                when {
                    request.headerValues("if-none-match").any { it?.matchesEtag(etag) == true } -> {
                        closeOldResponse(response)
                        Response(Status.NOT_MODIFIED).withSafeHeadersFrom(response).header("etag", etag)
                    }

                    upstreamEtag == null -> response.header("etag", etag)

                    else -> response
                }
            }
        }

        // If-None-Match is "*" or a list of entity tags, compared with the weak comparison
        // function, so the W/ prefix is ignored (RFC 9110, section 13.1.2)
        private fun String.matchesEtag(etag: String) = this == etag ||
            split(",").map { it.trim() }.any { it == "*" || it.removePrefix("W/") == etag.removePrefix("W/") }

        private fun closeOldResponse(response: Response) =
            try {
                response.close()
            } catch (ignored: Exception) {
            }

        private fun isStreamingResponse(response: Response): Boolean = response.body.length == null

        private fun Response.withSafeHeadersFrom(sourceResponse: Response) =
            SAFE_HEADERS.fold(this) { response, headerName ->
                response.headerIfPresent(
                    headerName,
                    sourceResponse.header(headerName)
                )
            }

        private fun Response.headerIfPresent(name: String, value: String?) = if (value != null) {
            this.header(name, value)
        } else {
            this
        }

        private fun generateStrongEtag(content: ByteArray): String = "\"${content.hash().toHex()}\""

        private fun ByteArray.hash(): ByteArray = sha256.get().digest(this)

        private fun ByteArray.toHex() = joinToString("") { "%02x".format(it) }

        companion object {
            private val SAFE_HEADERS = listOf("date", "last-modified", "cache-control", "expires", "set-cookie", "vary", "surrogate-key")
        }
    }

    /**
     * Set a Header on the response message.
     */
    fun SetHeader(name: String, value: String?) = Filter { next -> { next(it).header(name, value) } }

    /**
     * Modify response with lenses
     */
    fun Modify(vararg modifiers: (Response) -> Response): Filter = Filter { next -> { next(it).with(*modifiers) } }

    /**
     * Only include headers matching the given names
     */
    fun IncludeHeaders(vararg headerNames: String) = Filter { next ->
        {
            next(it).let { response ->
                response.replaceHeaders(response.headers.filter { (key, _) -> headerNames.contains(key) })
            }
        }
    }

    /**
     * Exclude headers matching the given names
     */
    fun ExcludeHeaders(vararg headerNames: String) = Filter { next ->
        {
            next(it).let { response ->
                response.replaceHeaders(response.headers.filter { (key, _) -> !headerNames.contains(key) })
            }
        }
    }
}

typealias HttpTransactionLabeler = (HttpTransaction) -> HttpTransaction
