/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.a2a.capabilities

import dev.forkhandles.result4k.map
import dev.forkhandles.result4k.recover
import org.http4k.ai.a2a.client.A2AClient
import org.http4k.ai.a2a.model.ContextId
import org.http4k.ai.a2a.model.TaskState
import org.http4k.ai.mcp.stateless.ToolResponse.Error
import org.http4k.ai.mcp.stateless.ToolResponse.Ok
import org.http4k.ai.mcp.stateless.model.Content.Text
import org.http4k.ai.mcp.stateless.model.Tool
import org.http4k.ai.mcp.stateless.server.capability.ToolCapability
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.lens.stateless.with

fun ListTasks(clientFor: (Request) -> A2AClient) = ToolCapability(
    Tool(
        "list_tasks",
        "List A2A tasks, optionally filtered by context or status",
        contextIdArg, statusFilterArg, pageSizeArg,
        output = taskPageOutput
    )
) { req ->
    clientFor(req.connectRequest ?: Request(GET, ""))
        .tasks().list(
            contextId = contextIdArg(req)?.let(ContextId::of),
            status = statusFilterArg(req)?.let(TaskState::valueOf),
            pageSize = pageSizeArg(req)
        )
        .map { Ok().with(taskPageOutput of it) }
        .recover { Error(listOf(Text(it.toString()))) }
}
