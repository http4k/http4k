/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.server.protocol

import org.http4k.ai.mcp.stateless.protocol.ServerMetaData
import org.http4k.ai.mcp.stateless.protocol.messages.McpDiscover

fun discoverResultFor(metaData: ServerMetaData) = McpDiscover.Response.Result(
    supportedVersions = metaData.protocolVersions.toList(),
    capabilities = metaData.capabilities,
    instructions = metaData.instructions
)
