/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.wiretap.client

import org.http4k.core.HttpHandler
import org.http4k.routing.bind
import org.http4k.routing.routes
import org.http4k.template.DatastarElementRenderer
import org.http4k.template.TemplateRenderer
import org.http4k.wiretap.WiretapFunction
import org.http4k.wiretap.domain.Direction.Outbound
import org.http4k.wiretap.domain.TransactionStore
import java.time.Clock

fun OutboundClient(
    httpClient: HttpHandler,
    clock: Clock,
    transactions: TransactionStore,
) = object : WiretapFunction {
    private val sendRequest = SendRequest(clock, Outbound, httpClient)

    override fun http(elements: DatastarElementRenderer, html: TemplateRenderer) =
        "outbound" bind routes(
            sendRequest.http(elements, html),
            FormatBody(),
            EditHeaders(elements, "/_wiretap/outbound/", ""),
            Index("", html, transactions, "/_wiretap/outbound/", "Outbound Client"),
        )

    override fun mcp() = sendRequest.mcp()
}
