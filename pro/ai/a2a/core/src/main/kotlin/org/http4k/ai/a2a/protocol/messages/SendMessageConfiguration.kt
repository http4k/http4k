/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.a2a.protocol.messages

import org.http4k.ai.a2a.model.TaskPushNotificationConfig
import org.http4k.connect.model.MimeType
import se.ansman.kotshi.JsonSerializable

@JsonSerializable
data class SendMessageConfiguration(
    val acceptedOutputModes: List<MimeType>? = null,
    val historyLength: Int? = null,
    val taskPushNotificationConfig: TaskPushNotificationConfig? = null,
    val returnImmediately: Boolean = false
)
