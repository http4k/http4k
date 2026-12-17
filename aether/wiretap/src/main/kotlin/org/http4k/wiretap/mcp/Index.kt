/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.wiretap.mcp

import org.http4k.core.Method.GET
import org.http4k.core.Response
import org.http4k.core.Status.Companion.OK
import org.http4k.lens.html
import org.http4k.routing.bind
import org.http4k.template.TemplateRenderer
import org.http4k.template.ViewModel
import org.http4k.wiretap.util.Json
import org.http4k.wiretap.util.SignalModel

fun Index(html: TemplateRenderer, model: ViewModel) = "/" bind GET to {
    Response(OK).html(html(model))
}

data object Index : ViewModel {
    val initialSignals = Json.asFormatString(McpClientSignals())
}

data object NoMcpServerFound : ViewModel {
    val initialSignals = Json.asFormatString(McpClientSignals())
}

data class McpClientSignals(
    val activeTab: String = "tools",
    val selectedItem: String = "",
    val selectedServerId: String = "",
    val iframeVisible: Boolean = false
) : SignalModel
