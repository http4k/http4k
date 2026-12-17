/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.conformance.server.tools

import dev.forkhandles.result4k.get
import dev.forkhandles.result4k.map
import dev.forkhandles.result4k.mapFailure
import org.http4k.ai.mcp.SamplingRequest
import org.http4k.ai.mcp.SamplingResponse
import org.http4k.ai.mcp.SamplingResponse.Task
import org.http4k.ai.mcp.ToolResponse.Error
import org.http4k.ai.mcp.ToolResponse.Ok
import org.http4k.ai.mcp.model.Content.Text
import org.http4k.ai.mcp.model.Message
import org.http4k.ai.mcp.model.Tool
import org.http4k.ai.mcp.model.ToolChoice
import org.http4k.ai.mcp.model.ToolChoiceMode
import org.http4k.ai.mcp.model.string
import org.http4k.ai.model.MaxTokens
import org.http4k.ai.model.Role.Companion.User
import org.http4k.routing.bind

val prompt = Tool.Arg.string().required("prompt")

fun samplingTool() = Tool("test_sampling", "test_sampling", prompt) bind {
    it.client.sample(
        SamplingRequest(
            messages = listOf(Message(User, Text(prompt(it)))),
            maxTokens = MaxTokens.of(10000),
            tools = emptyList(),
            toolChoice = ToolChoice(ToolChoiceMode.auto)
        )
    ).toList()
        .first()
        .map {
            when (it) {
                is SamplingResponse.Ok -> Ok(it.content.toString())
                is Task -> error("Unexpected task response")
                is SamplingResponse.Error -> Error(it.message)
            }
        }
        .mapFailure { Error("Problem with response") }
        .get()
}
