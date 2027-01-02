/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.conformance.server.resources

import org.http4k.ai.mcp.stateless.server.capability.ResourceCapability
import org.http4k.ai.mcp.stateless.server.capability.resources
import org.http4k.ai.mcp.stateless.server.protocol.Resources

/**
 * CapabilityPack containing Resource tests defined in the the MCP Conformance Test Suite
 */
fun ConformanceResources(extra: List<ResourceCapability> = emptyList()): Resources {
    val all = listOf(
        staticTextResource(),
        staticBinaryResource(),
        templateResource(),
        watchedResource()
    ) + extra
    return resources(all)
}
