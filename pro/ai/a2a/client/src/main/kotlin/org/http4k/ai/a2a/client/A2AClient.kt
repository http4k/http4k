/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.a2a.client

import org.http4k.ai.a2a.A2AResult
import org.http4k.ai.a2a.model.AgentCard
import org.http4k.ai.a2a.model.AuthenticationInfo
import org.http4k.ai.a2a.model.ContextId
import org.http4k.ai.a2a.model.Message
import org.http4k.ai.a2a.model.MessageResponse
import org.http4k.ai.a2a.model.PageToken
import org.http4k.ai.a2a.model.PushNotificationConfigId
import org.http4k.ai.a2a.model.Task
import org.http4k.ai.a2a.model.TaskId
import org.http4k.ai.a2a.model.TaskPage
import org.http4k.ai.a2a.model.TaskPushNotificationConfig
import org.http4k.ai.a2a.model.TaskState
import org.http4k.ai.a2a.protocol.messages.SendMessageConfiguration
import org.http4k.core.Uri
import java.time.Instant

interface A2AClient : AutoCloseable {
    fun agentCard(): A2AResult<AgentCard>
    fun extendedAgentCard(): A2AResult<AgentCard>
    fun message(message: Message, configuration: SendMessageConfiguration? = null, metadata: Map<String, Any>? = null): A2AResult<MessageResponse>
    fun messageStream(message: Message, configuration: SendMessageConfiguration? = null, metadata: Map<String, Any>? = null): A2AResult<MessageResponse>
    fun tasks(): Tasks
    fun pushNotificationConfigs(): PushNotificationConfigs

    interface Tasks {
        fun get(taskId: TaskId, historyLength: Int? = null): A2AResult<Task>
        fun cancel(taskId: TaskId, metadata: Map<String, Any>? = null): A2AResult<Task>
        fun subscribe(taskId: TaskId): A2AResult<MessageResponse>
        fun list(
            contextId: ContextId? = null,
            status: TaskState? = null,
            pageSize: Int? = null,
            pageToken: PageToken? = null,
            historyLength: Int? = null,
            statusTimestampAfter: Instant? = null,
            includeArtifacts: Boolean? = null
        ): A2AResult<TaskPage>
    }

    interface PushNotificationConfigs {
        fun set(taskId: TaskId, url: Uri, token: String? = null, authentication: AuthenticationInfo? = null): A2AResult<TaskPushNotificationConfig>
        fun get(taskId: TaskId, id: PushNotificationConfigId): A2AResult<TaskPushNotificationConfig>
        fun list(taskId: TaskId, pageSize: Int? = null, pageToken: PageToken? = null): A2AResult<List<TaskPushNotificationConfig>>
        fun delete(taskId: TaskId, id: PushNotificationConfigId): A2AResult<PushNotificationConfigId>
    }
}
