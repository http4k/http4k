/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.wiretap.mcp.apps

import org.http4k.ai.mcp.apps.McpApps
import org.http4k.ai.mcp.apps.endpoints.ReadUiResource
import org.http4k.ai.mcp.apps.endpoints.ToolCall
import org.http4k.ai.mcp.server.capability.CapabilityPack
import org.http4k.routing.RoutingHttpHandler
import org.http4k.routing.bind
import org.http4k.routing.routes
import org.http4k.template.DatastarElementRenderer
import org.http4k.template.TemplateRenderer
import org.http4k.wiretap.WiretapFunction

fun Apps(mcpApps: McpApps) = object : WiretapFunction {
    override fun http(
        elements: DatastarElementRenderer,
        html: TemplateRenderer
    ): RoutingHttpHandler = "/apps" bind routes(
        ReadUiResource(mcpApps),
        ToolCall(mcpApps),
        TabContent(mcpApps.tools(), elements),
    )

    override fun mcp() = CapabilityPack()
}
