/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.wiretap.client

import org.http4k.core.Method.GET
import org.http4k.core.Response
import org.http4k.core.Status.Companion.OK
import org.http4k.lens.html
import org.http4k.routing.RoutingHttpHandler
import org.http4k.routing.bind
import org.http4k.template.TemplateRenderer
import org.http4k.template.ViewModel
import org.http4k.wiretap.domain.TransactionId
import org.http4k.wiretap.domain.TransactionStore
import org.http4k.wiretap.util.Json
import org.http4k.wiretap.util.SignalModel

fun Index(
    defaultUrl: String,
    html: TemplateRenderer,
    transactions: TransactionStore,
    basePath: String,
    pageTitle: String
): RoutingHttpHandler =
    "/" bind GET to { req ->
        val importId = req.query("import")?.toLongOrNull()?.let { TransactionId.of(it) }
        val tx = importId?.let { transactions.get(it) }

        when (tx) {
            null -> Response(OK).html(
                html(
                    Index(
                        ClientSignals(url = defaultUrl),
                        basePath = basePath,
                        pageTitle = pageTitle
                    )
                )
            )

            else -> {
                val request = tx.transaction.request
                val ct = request.headers
                    .firstOrNull { it.first.equals("Content-Type", ignoreCase = true) }
                    ?.second ?: ""

                val headers = when {
                    request.headers.isEmpty() -> mapOf("0" to HeaderEntry())

                    else -> request.headers.mapIndexed { index, (name, value) ->
                        index.toString() to HeaderEntry(name, value ?: "")
                    }.toMap()
                }

                val signals = ClientSignals(
                    method = request.method.name,
                    url = request.uri.toString(),
                    headers = headers,
                    contentType = ct,
                    body = request.bodyString()
                )
                Response(OK).html(
                    html(
                        Index(
                            signals,
                            basePath,
                            pageTitle
                        )
                    )
                )
            }
        }
    }

data class HeaderEntry(val name: String = "", val value: String = "")

data class ClientSignals(
    val url: String = "",
    val method: String = GET.name,
    val headers: Map<String, HeaderEntry> = mapOf("0" to HeaderEntry()),
    val contentType: String? = null,
    val body: String? = null
) : SignalModel

data class Index(
    val signals: ClientSignals,
    val basePath: String = "/_wiretap/inbound/",
    val pageTitle: String = "Inbound Client"
) : ViewModel {
    val initialSignals = Json.asFormatString(signals)
    val initialHeaderRows = headerRowsView(signals.headers, basePath)
    val navInbound = basePath.contains("inbound")
    val navOutbound = basePath.contains("outbound")
}
