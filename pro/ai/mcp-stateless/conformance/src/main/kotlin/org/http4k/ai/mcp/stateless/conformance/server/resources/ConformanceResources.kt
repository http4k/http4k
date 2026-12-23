/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 */
package org.http4k.ai.mcp.stateless.conformance.server.resources

import org.http4k.ai.mcp.stateless.server.capability.ResourceCapability
import org.http4k.ai.mcp.stateless.server.capability.ServerCapability

import org.http4k.ai.mcp.stateless.server.capability.resources
import org.http4k.ai.mcp.stateless.server.protocol.Resources

/**
 * CapabilityPack containing Resource tests defined in the the MCP Conformance Test Suite
 */
fun ConformanceResources(vararg extra: ServerCapability): Resources {
    val all = listOf(
        staticTextResource(),
        staticBinaryResource(),
        templateResource(),
        watchedResource()
    ) + extra.flatMap { it }.filterIsInstance<ResourceCapability>()
    return resources(all)
}
