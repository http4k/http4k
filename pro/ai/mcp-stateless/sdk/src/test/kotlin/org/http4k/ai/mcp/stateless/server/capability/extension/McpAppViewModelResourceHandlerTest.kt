/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.server.capability.extension

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.ai.mcp.stateless.ResourceRequest
import org.http4k.ai.mcp.stateless.ResourceResponse
import org.http4k.ai.mcp.stateless.model.Content
import org.http4k.ai.mcp.stateless.model.McpUri
import org.http4k.ai.mcp.stateless.model.Resource
import org.http4k.ai.mcp.stateless.model.apps.McpAppResourceMeta
import org.http4k.ai.mcp.stateless.model.apps.McpApps.MIME_TYPE
import org.http4k.template.ViewModel
import org.junit.jupiter.api.Test

class McpAppViewModelResourceHandlerTest {

    object Foo : ViewModel

    @Test
    fun `can create an resource renderer with a template renderer`() {
        val uiUri = "ui://foobar"
        val handler = McpAppViewModelResourceHandler({ "hello" }) { Foo }

        assertThat(
            handler(ResourceRequest(McpUri.of(uiUri))),
            equalTo(ResourceResponse.Ok(Resource.Content.Text("hello", McpUri.of(uiUri), MIME_TYPE,
                Content.Meta(ui = McpAppResourceMeta(prefersBorder = null))
            )))
        )
    }
}
