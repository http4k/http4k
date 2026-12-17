/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.a2a.server

import org.http4k.ai.a2a.MessageHandler
import org.http4k.ai.a2a.model.AgentCard
import org.http4k.ai.a2a.server.notification.PushNotificationUrlPolicy
import org.http4k.ai.a2a.server.notification.PushNotificationUrlPolicy.Companion.AllowAll
import org.http4k.ai.a2a.server.storage.PushNotificationConfigStorage
import org.http4k.ai.a2a.server.storage.TaskStorage
import org.http4k.routing.a2aJsonRpc
import org.http4k.server.PolyServerConfig
import org.http4k.server.asServer

/**
 * Convienience method to construct an A2a server from a MessageHandeler. Uses InMemory versions of the
 * Tasks and
 */
fun MessageHandler.asServer(
    cfg: PolyServerConfig,
    agentCard: AgentCard,
    tasks: TaskStorage = TaskStorage.InMemory(),
    pushNotifications: PushNotificationConfigStorage = PushNotificationConfigStorage.InMemory(),
    subscriptions: TaskSubscriptions = TaskSubscriptions.InMemory(),
    rpcPath: String = "/",
    pushNotificationUrlPolicy: PushNotificationUrlPolicy = AllowAll,
) = a2aJsonRpc(
    agentCard,
    tasks,
    subscriptions,
    pushNotifications,
    rpcPath,
    pushNotificationUrlPolicy,
    messageHandler = this
).asServer(cfg)
