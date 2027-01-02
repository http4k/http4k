/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.protocol.messages

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.ai.mcp.stateless.util.McpJson
import org.http4k.core.ContentType.Companion.APPLICATION_JSON
import org.http4k.testing.Approver
import org.http4k.testing.assertApproved

/**
 * Writes the message as JSON, approves that JSON, and reads it back to the same message.
 */
inline fun <reified T : Any> Approver.roundTrips(message: T) {
    val json = McpJson.asFormatString(message)
    assertApproved(json, APPLICATION_JSON)
    assertThat(McpJson.asA<T>(json), equalTo(message))
}
