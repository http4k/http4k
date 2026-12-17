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
import org.http4k.wiretap.domain.Direction.Inbound
import org.http4k.wiretap.domain.TransactionStore
import java.time.Clock

fun InboundClient(
    clock: Clock,
    transactions: TransactionStore,
    proxy: HttpHandler
) = object : WiretapFunction {
    private val sendRequest = SendRequest(clock, Inbound, proxy)

    override fun http(elements: DatastarElementRenderer, html: TemplateRenderer) =
        "inbound" bind routes(
            sendRequest.http(elements, html),
            FormatBody(),
            EditHeaders(elements, "/_wiretap/inbound/", "/"),
            Index("/", html, transactions, "/_wiretap/inbound/", "Inbound Client"),
        )

    override fun mcp() = sendRequest.mcp()
}
