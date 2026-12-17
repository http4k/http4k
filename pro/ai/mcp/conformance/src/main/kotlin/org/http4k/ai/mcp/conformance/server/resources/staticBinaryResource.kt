/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.conformance.server.resources

import org.http4k.ai.mcp.ResourceResponse
import org.http4k.ai.mcp.conformance.server.tools.imageContent
import org.http4k.ai.mcp.model.Resource
import org.http4k.ai.mcp.model.ResourceName
import org.http4k.core.Uri
import org.http4k.routing.bind

fun staticBinaryResource() =
    Resource.Static(Uri.of("test://static-binary"), ResourceName.of("static-binary"), null, imageContent.mimeType) bind {
        ResourceResponse.Ok(
            listOf(
                Resource.Content.Blob(
                    imageContent.data,
                    Uri.of("test://static-binary"),
                    imageContent.mimeType
                )
            )
        )
    }
