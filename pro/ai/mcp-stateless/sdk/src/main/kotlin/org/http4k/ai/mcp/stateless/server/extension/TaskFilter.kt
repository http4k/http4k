/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.server.extension

import org.http4k.ai.mcp.stateless.ToolFilter
import org.http4k.ai.mcp.stateless.model.TaskSupport
import org.http4k.ai.mcp.stateless.model.ToolExecution
import org.http4k.ai.mcp.stateless.server.capability.ToolCapability

/**
 * A [ToolFilter] which also declares, on the tool it wraps, how that tool supports tasks.
 */
class TaskFilter(val support: TaskSupport, private val filter: ToolFilter) : ToolFilter by filter {
    fun then(capability: ToolCapability) =
        capability.copy(handler = this(capability), execution = ToolExecution(support))
}
