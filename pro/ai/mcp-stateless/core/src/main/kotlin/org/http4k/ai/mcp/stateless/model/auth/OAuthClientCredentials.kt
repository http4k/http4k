/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.model.auth

import org.http4k.ai.mcp.stateless.protocol.McpExtension

/**
 * The OAuth Client Credentials extension: the client gets its token with the client_credentials grant.
 */
object OAuthClientCredentials : McpExtension {
    override val name = "io.modelcontextprotocol/oauth-client-credentials"
    override val config = mapOf<String, Any>()
}
