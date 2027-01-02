/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.conformance.server.resources

import org.http4k.ai.mcp.stateless.ResourceResponse
import org.http4k.ai.mcp.stateless.model.McpUri
import org.http4k.ai.mcp.stateless.model.Resource
import org.http4k.ai.mcp.stateless.model.ResourceName
import org.http4k.connect.model.MimeType
import org.http4k.routing.stateless.bind

fun watchedResource() =
    Resource.Static(McpUri.of("test://watched-resource"), ResourceName.of("watched-resource"), null, MimeType.TEXT_PLAIN) bind {
        ResourceResponse.Ok(
            listOf(
                Resource.Content.Text(
                    "Watched resource content.",
                    McpUri.of("test://watched-resource"),
                    MimeType.TEXT_PLAIN
                )
            )
        )
    }
