/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.a2a.server.notification

import org.http4k.ai.a2a.model.AuthScheme
import org.http4k.ai.a2a.model.StreamItem
import org.http4k.ai.a2a.model.Task
import org.http4k.ai.a2a.model.TaskPushNotificationConfig
import org.http4k.ai.a2a.util.A2AJson
import org.http4k.client.JavaHttpClient
import org.http4k.core.ContentType.Companion.APPLICATION_JSON
import org.http4k.core.HttpHandler
import org.http4k.core.Method.POST
import org.http4k.core.Request

fun interface PushNotificationSender {
    operator fun invoke(task: Task, config: TaskPushNotificationConfig)

    companion object {
        fun Http(
            http: HttpHandler = JavaHttpClient(),
            urlPolicy: PushNotificationUrlPolicy = PushNotificationUrlPolicy.Default
        ) =
            PushNotificationSender { task, config ->
                if (!urlPolicy(config.url)) return@PushNotificationSender
                http(
                    Request(POST, config.url)
                        .header("Content-Type", APPLICATION_JSON.toHeaderValue())
                        .body(A2AJson.asJsonString(task as StreamItem, StreamItem::class))
                        .withAuth(config)
                )
            }

        val NoOp = PushNotificationSender { _, _ -> }
    }
}

private fun Request.withAuth(config: TaskPushNotificationConfig): Request {
    val token = config.token ?: return this
    val auth = config.authentication ?: return this

    return when (auth.scheme) {
        AuthScheme.BEARER -> header("Authorization", "Bearer $token")
        AuthScheme.API_KEY -> header("X-API-Key", token)
        else -> this
    }
}
