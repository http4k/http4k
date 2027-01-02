/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.model

import se.ansman.kotshi.JsonSerializable

@JsonSerializable
data class CompletionContext(val arguments: Map<String, String> = emptyMap()) {
    constructor(vararg arguments: Pair<String, String>) : this(mapOf(*arguments))
}
