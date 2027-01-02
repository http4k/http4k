/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless

import org.http4k.ai.mcp.stateless.model.McpUri
import org.http4k.ai.mcp.stateless.model.SkillDigest
import org.http4k.core.Response
import org.http4k.jsonrpc.ErrorMessage

/**
 * Sealed type encapsulating the known failure modes of MCP clients
 */
sealed interface McpError {

    /**
     * Standard error returned within the MCP protocol
     */
    data class Protocol(val error: ErrorMessage) : McpError

    /**
     * HTTP error, most commonly thrown during sending of a request
     */
    data class Http(val response: Response) : McpError

    /**
     * It's a timeout when waiting for a response to complete
     */
    data object Timeout : McpError

    /**
     * Unexpected error
     */
    data class Internal(val cause: Exception) : McpError

    /**
     * A skill file the server sent does not match the skill entry it listed
     */
    data class Skill(val mismatch: SkillMismatch) : McpError
}

/**
 * How a skill file failed its check against the entry that lists it.
 */
sealed interface SkillMismatch {
    val uri: McpUri

    /**
     * The entry does not list this URI, so it was not read.
     */
    data class NotListed(override val uri: McpUri) : SkillMismatch

    /**
     * The entry lists this URI, but the server sent no contents for it.
     */
    data class NoContents(override val uri: McpUri) : SkillMismatch

    /**
     * The file's byte length is not the size the entry lists.
     */
    data class Size(override val uri: McpUri, val listed: Int, val received: Int) : SkillMismatch

    /**
     * The file's SHA-256 digest is not the digest the entry lists.
     */
    data class Digest(override val uri: McpUri, val listed: SkillDigest, val received: SkillDigest) : SkillMismatch

    /**
     * A field of the `SKILL.md` frontmatter is not the value the entry lists.
     */
    data class Frontmatter(override val uri: McpUri, val field: String) : SkillMismatch
}
