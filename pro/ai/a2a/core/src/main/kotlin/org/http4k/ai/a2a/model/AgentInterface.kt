/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.a2a.model

import org.http4k.ai.a2a.protocol.ProtocolVersion
import org.http4k.core.Uri
import se.ansman.kotshi.JsonSerializable

@JsonSerializable
data class AgentInterface(
    val url: Uri,
    val protocolBinding: String,
    val protocolVersion: ProtocolVersion,
    val tenant: Tenant? = null
)
