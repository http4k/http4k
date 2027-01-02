/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.util

import org.http4k.format.MoshiObject

object McpJson : ConfigurableMcpJson()

fun McpNodeType.errorCode(): Int? = (this as? MoshiObject)?.get("code")?.let { McpJson.integer(it).toInt() }

fun McpNodeType.errorMessage(): String? = (this as? MoshiObject)?.get("message")?.let { McpJson.text(it) }
