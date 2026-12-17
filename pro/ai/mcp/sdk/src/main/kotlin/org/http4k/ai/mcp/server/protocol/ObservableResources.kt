/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.server.protocol

import org.http4k.ai.mcp.protocol.McpException
import org.http4k.ai.mcp.protocol.messages.McpResource
import org.http4k.core.Uri
import org.http4k.jsonrpc.ErrorMessage.Companion.MethodNotFound

/**
 * Provides notification telling the client of changes to a particular resource
 */
interface ObservableResources : Resources {
    fun triggerUpdated(uri: Uri): Unit = throw McpException(MethodNotFound)

    fun subscribe(session: Session, req: McpResource.Subscribe.Request.Params, fn: (Uri) -> Unit): Unit =
        throw McpException(MethodNotFound)

    fun unsubscribe(session: Session, req: McpResource.Unsubscribe.Request.Params): Unit = throw McpException(MethodNotFound)
}
