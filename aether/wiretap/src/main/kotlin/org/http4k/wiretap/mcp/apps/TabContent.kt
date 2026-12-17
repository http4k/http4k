/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.wiretap.mcp.apps

import org.http4k.ai.mcp.apps.model.AvailableMcpApp
import org.http4k.core.Method.GET
import org.http4k.routing.bind
import org.http4k.template.DatastarElementRenderer
import org.http4k.template.ViewModel
import org.http4k.wiretap.mcp.McpAppsTabResetSignals
import org.http4k.wiretap.mcp.mcpTabResponse

data class TabContent(val apps: List<AvailableMcpApp>) : ViewModel

fun TabContent(mcpApps: List<AvailableMcpApp>, elements: DatastarElementRenderer) =
    "/" bind GET to {
        elements.mcpTabResponse(TabContent(mcpApps), McpAppsTabResetSignals())
    }
