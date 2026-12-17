/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.wiretap.domain

import org.http4k.core.HttpMessage
import org.http4k.core.queries
import org.http4k.core.toCurl
import org.http4k.lens.contentType
import org.http4k.wiretap.util.formatBody
import java.time.Clock
import java.time.format.DateTimeFormatter.ISO_INSTANT
import java.time.format.DateTimeFormatter.ofPattern

private val TIME_FORMAT = ofPattern("HH:mm:ss.SSS")

private fun List<Pair<String, String?>>.toHeaderEntries() = map { HeaderEntry(it.first, it.second ?: "") }

internal fun WiretapTransaction.toSummary(clock: Clock): TransactionSummary {
    val uri = transaction.request.uri
    return TransactionSummary(
        id = id,
        direction = direction,
        method = transaction.request.method.name,
        uri = uri.toString(),
        path = if (uri.query.isBlank()) uri.path else "${uri.path}?${uri.query}",
        host = when {
            direction != Direction.Outbound -> ""
            uri.host.isEmpty() -> ""
            uri.port != null -> "${uri.host}:${uri.port}"
            else -> uri.host
        },
        status = transaction.response.status.code,
        durationMs = transaction.duration.toMillis(),
        timestamp = TIME_FORMAT.withZone(clock.zone).format(transaction.start),
        isChaos = transaction.response.headerValues("x-http4k-chaos").firstOrNull() != null,
        isReplay = transaction.request.header("x-http4k-wiretap") == "replay",
        chaosInfo = transaction.response.headerValues("x-http4k-chaos").firstOrNull()
    )
}

internal fun WiretapTransaction.toDetail(clock: Clock): TransactionDetail {
    val req = transaction.request
    val resp = transaction.response
    return TransactionDetail(
        id = id,
        direction = direction,
        method = req.method.name,
        uri = req.uri.toString(),
        status = resp.status.code,
        durationMs = transaction.duration.toMillis(),
        timestamp = TIME_FORMAT.withZone(clock.zone).format(transaction.start),
        queryParams = req.uri.queries().toHeaderEntries(),
        requestHeaders = req.headers.toHeaderEntries(),
        responseHeaders = resp.headers.toHeaderEntries(),
        requestBody = req.prettifyBody(),
        responseBody = resp.prettifyBody(),
        curl = req.toCurl(),
        traceId = traceparent(),
        isChaos = resp.headerValues("x-http4k-chaos").firstOrNull() != null,
        isReplay = req.header("x-http4k-wiretap") == "replay"
    )
}

internal fun HttpMessage.prettifyBody() =
    formatBody(body.stream.reader().readText(), contentType()?.value ?: "")

internal fun WiretapTransaction.traceparent(): OtelTraceId? =
    (transaction.request.header("traceparent") ?: transaction.response.header("traceparent"))
        ?.split("-")?.getOrNull(1)?.let { OtelTraceId.of(it) }

internal fun WiretapTransaction.toHar(): Har {
    val req = transaction.request
    val resp = transaction.response
    val bodyText = req.prettifyBody()
    val respBodyText = resp.prettifyBody()
    val headersRaw = req.headers.sumOf { "${it.first}: ${it.second}\r\n".length } + 2
    val respHeadersRaw = resp.headers.sumOf { "${it.first}: ${it.second}\r\n".length } + 2

    return Har(
        log = HarLog(
            entries = listOf(
                HarEntry(
                    startedDateTime = ISO_INSTANT.format(transaction.start),
                    time = transaction.duration.toMillis(),
                    request = HarRequest(
                        method = req.method.name,
                        url = req.uri.toString(),
                        httpVersion = req.version,
                        headers = req.headers.map { HarHeader(it.first, it.second ?: "") },
                        queryString = req.uri.queries().map { HarQueryParam(it.first, it.second ?: "") },
                        headersSize = headersRaw,
                        bodySize = bodyText.length,
                        postData = bodyText.takeIf { it.isNotEmpty() }?.let {
                            HarPostData(
                                mimeType = req.contentType()?.value ?: "",
                                text = it
                            )
                        }
                    ),
                    response = HarResponse(
                        status = resp.status.code,
                        statusText = resp.status.description,
                        httpVersion = resp.version,
                        headers = resp.headers.map { HarHeader(it.first, it.second ?: "") },
                        content = HarContent(
                            size = respBodyText.length,
                            mimeType = resp.contentType()?.value ?: "",
                            text = respBodyText
                        ),
                        headersSize = respHeadersRaw,
                        bodySize = respBodyText.length
                    ),
                    timings = HarTimings(wait = transaction.duration.toMillis())
                )
            )
        )
    )
}

internal fun TransactionSummary.matches(filter: TransactionFilter) =
    (filter.direction == null || direction == filter.direction) &&
        (filter.method == null || method == filter.method.name) &&
        (filter.status == null || status == filter.status.code) &&
        (filter.path == null || uri.lowercase().contains(filter.path.lowercase())) &&
        (filter.host == null || host.lowercase().contains(filter.host.lowercase()))
