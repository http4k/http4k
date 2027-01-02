/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.model

/**
 * Whether a tool runs as a task: never (the default when a tool does not say), when asked, or always.
 */
enum class TaskSupport { forbidden, optional, required }
