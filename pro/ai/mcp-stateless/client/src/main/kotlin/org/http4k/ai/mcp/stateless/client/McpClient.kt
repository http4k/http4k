/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.client

import org.http4k.ai.mcp.stateless.CompletionRequest
import org.http4k.ai.mcp.stateless.CompletionResponse
import org.http4k.ai.mcp.stateless.ElicitationResponse
import org.http4k.ai.mcp.stateless.McpResult
import org.http4k.ai.mcp.stateless.PromptRequest
import org.http4k.ai.mcp.stateless.PromptResponse
import org.http4k.ai.mcp.stateless.ResourceRequest
import org.http4k.ai.mcp.stateless.ResourceResponse
import org.http4k.ai.mcp.stateless.ToolRequest
import org.http4k.ai.mcp.stateless.ToolResponse
import org.http4k.ai.mcp.stateless.model.LogMessage
import org.http4k.ai.mcp.stateless.model.McpUri
import org.http4k.ai.mcp.stateless.model.Progress
import org.http4k.ai.mcp.stateless.model.PromptName
import org.http4k.ai.mcp.stateless.model.Reference
import org.http4k.ai.mcp.stateless.model.Resource
import org.http4k.ai.mcp.stateless.model.SkillEntry
import org.http4k.ai.mcp.stateless.model.TaskId
import org.http4k.ai.mcp.stateless.protocol.VersionedMcpEntity
import org.http4k.ai.mcp.stateless.protocol.messages.McpPrompt
import org.http4k.ai.mcp.stateless.protocol.messages.McpResource
import org.http4k.ai.mcp.stateless.protocol.messages.McpTask
import org.http4k.ai.mcp.stateless.protocol.messages.McpTool
import org.http4k.ai.model.ToolName

interface McpClient : AutoCloseable {

    fun stop() = close()

    fun discover(): McpResult<VersionedMcpEntity>

    fun tools(): Tools
    fun prompts(): Prompts
    fun resources(): Resources
    fun completions(): Completions
    fun tasks(): Tasks
    fun skills(): Skills

    interface Tools {
        fun list(): McpResult<List<McpTool>>

        fun call(
            name: ToolName,
            request: ToolRequest = ToolRequest(), onProgress: ((Progress) -> Unit)? = null,
            onLog: ((LogMessage) -> Unit)? = null
        ): McpResult<ToolResponse>

        fun onListChanged(handler: () -> Unit): McpResult<AutoCloseable>
    }

    interface Prompts {
        fun list(): McpResult<List<McpPrompt>>
        fun get(
            name: PromptName,
            request: PromptRequest, onProgress: ((Progress) -> Unit)? = null,
            onLog: ((LogMessage) -> Unit)? = null
        ): McpResult<PromptResponse>

        fun onListChanged(handler: () -> Unit): McpResult<AutoCloseable>
    }

    interface Resources {
        fun list(): McpResult<List<McpResource>>
        fun listTemplates(): McpResult<List<McpResource>>
        fun read(
            request: ResourceRequest, onProgress: ((Progress) -> Unit)? = null,
            onLog: ((LogMessage) -> Unit)? = null
        ): McpResult<ResourceResponse>

        fun onListChanged(handler: () -> Unit): McpResult<AutoCloseable>

        fun subscribe(uri: McpUri, handler: () -> Unit): McpResult<AutoCloseable>
    }

    interface Completions {
        fun complete(
            ref: Reference,
            request: CompletionRequest
        ): McpResult<CompletionResponse>
    }

    interface Skills {
        fun list(): McpResult<List<SkillEntry>>

        fun get(uri: McpUri): McpResult<SkillEntry>

        /**
         * Reads one file of a skill the caller already holds, checked against that entry before it is returned.
         */
        fun read(skill: SkillEntry, uri: McpUri): McpResult<Resource.Content>

        /**
         * Lists the direct children of a skill directory. Asks the server first, and sends nothing more
         * unless it declares directory reads.
         */
        fun directory(uri: McpUri): McpResult<List<McpResource>>
    }

    interface Tasks {
        fun get(taskId: TaskId): McpResult<McpTask.Result>

        fun update(taskId: TaskId, inputResponses: Map<String, ElicitationResponse>): McpResult<Unit>

        fun cancel(taskId: TaskId): McpResult<Unit>
    }
}
