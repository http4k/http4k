/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.filter.stateless

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import io.opentelemetry.api.common.AttributeKey.stringKey
import io.opentelemetry.sdk.trace.ReadableSpan
import org.http4k.ai.mcp.stateless.model.McpUri
import org.http4k.ai.mcp.stateless.protocol.messages.McpResource
import org.junit.jupiter.api.Test

class ReadResourceSpanModifiersTest {

    private val span = recordingSpan()
    private val spanData get() = (span as ReadableSpan).toSpanData()

    @Test
    fun `sets request attributes on span`() {
        ReadResourceSpanModifiers(span, McpResource.Read.Request(
            McpResource.Read.Request.Params(McpUri.of("file://test")),
            id = 1
        ).asMcpRequest())

        assertThat(spanData.attributes.get(stringKey("gen_ai.operation.name")), equalTo(null))
        assertThat(spanData.attributes.get(stringKey("mcp.resource.uri")), equalTo("file://test"))
    }
}
