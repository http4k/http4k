/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.testing

import org.http4k.ai.mcp.stateless.client.McpClient
import org.http4k.ai.mcp.stateless.client.http.HttpMcpClient
import org.http4k.ai.mcp.stateless.protocol.ClientCapabilities
import org.http4k.ai.mcp.stateless.protocol.ClientProtocolCapability.ElicitationForm
import org.http4k.ai.mcp.stateless.protocol.ClientProtocolCapability.ElicitationUrl
import org.http4k.core.HttpHandler
import org.http4k.core.Uri

/**
 * In-memory MCP test client: the stateless client wired straight to the server handler (no network).
 */
fun HttpHandler.testMcpClient(
    baseUri: Uri = Uri.of("http://mcp/mcp"),
    capabilities: ClientCapabilities = ClientCapabilities(ElicitationForm, ElicitationUrl)
): McpClient = HttpMcpClient(baseUri, http = this, capabilities = capabilities)
