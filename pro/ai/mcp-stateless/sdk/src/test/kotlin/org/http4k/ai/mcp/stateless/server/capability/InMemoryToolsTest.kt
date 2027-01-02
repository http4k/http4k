/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.server.capability

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.ai.mcp.stateless.ToolRequest
import org.http4k.ai.mcp.stateless.ToolResponse
import org.http4k.ai.mcp.stateless.model.Tool
import org.http4k.ai.model.ToolName
import org.http4k.routing.stateless.bind
import org.junit.jupiter.api.Test

class InMemoryToolsTest {

    @Test
    fun `can invoke tool by name with a ToolRequest`() {
        val allTools = tools(Tool("my-tool", "a tool") bind { ToolResponse.Ok("hello") })

        val handler = allTools(ToolName.of("my-tool"))
        val response = handler(ToolRequest())

        assertThat(response, equalTo(ToolResponse.Ok("hello")))
    }
}
