/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.model.apps

import org.http4k.ai.mcp.stateless.protocol.McpExtension
import org.http4k.connect.model.MimeType

object McpApps : McpExtension {
    override val name = "io.modelcontextprotocol/ui"
    val MIME_TYPE = MimeType.of("text/html;profile=mcp-app")
    override val config = mapOf<String, Any>()
}
