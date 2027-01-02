/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.conformance.server.resources

import org.http4k.ai.mcp.stateless.ResourceResponse
import org.http4k.ai.mcp.stateless.model.Resource
import org.http4k.ai.mcp.stateless.model.ResourceName
import org.http4k.ai.mcp.stateless.model.ResourceUriTemplate
import org.http4k.connect.model.MimeType.Companion.APPLICATION_JSON
import org.http4k.routing.stateless.bind

fun templateResource() = Resource.Templated(
    ResourceUriTemplate.of("test://template/{id}/data"),
    ResourceName.of("template"),
    null,
    APPLICATION_JSON
) bind {
    ResourceResponse.Ok(
        listOf(
            Resource.Content.Text(
                "content for ${it.uri}",
                it.uri,
                APPLICATION_JSON
            )
        )
    )
}
