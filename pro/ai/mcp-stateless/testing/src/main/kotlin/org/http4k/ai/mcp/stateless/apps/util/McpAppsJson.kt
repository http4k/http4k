/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.apps.util

import com.squareup.moshi.JsonAdapter
import org.http4k.ai.mcp.stateless.util.ConfigurableMcpJson
import se.ansman.kotshi.KotshiJsonAdapterFactory

object McpAppsJson : ConfigurableMcpJson(McpAppsJsonFactory)

@KotshiJsonAdapterFactory
object McpAppsJsonFactory : JsonAdapter.Factory by KotshiMcpAppsJsonFactory
