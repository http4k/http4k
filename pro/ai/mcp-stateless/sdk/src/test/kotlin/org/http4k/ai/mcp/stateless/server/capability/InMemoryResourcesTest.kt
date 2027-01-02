/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.server.capability

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.ai.mcp.stateless.ResourceRequest
import org.http4k.ai.mcp.stateless.ResourceResponse
import org.http4k.ai.mcp.stateless.model.McpUri
import org.http4k.ai.mcp.stateless.model.Resource
import org.http4k.routing.stateless.bind
import org.junit.jupiter.api.Test

class InMemoryResourcesTest {

    @Test
    fun `can invoke resource by uri with a ResourceRequest`() {
        val expected = ResourceResponse.Ok(Resource.Content.Text("hello", McpUri.of("test://resource")))
        val allResources = resources(Resource.Static("test://resource", "my-resource") bind { expected })

        val response = allResources(ResourceRequest(McpUri.of("test://resource")))

        assertThat(response, equalTo(expected))
    }
}
