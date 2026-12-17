/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.wiretap.livingdoc

import org.http4k.wiretap.domain.Direction
import org.http4k.wiretap.domain.TraceDetail
import org.http4k.wiretap.domain.WiretapTransaction
import org.http4k.wiretap.util.MarkdownContent

object OutboundHttpSection : LivingDocSection {
    override fun renderMarkdown(detail: TraceDetail, transactions: List<WiretapTransaction>): MarkdownContent {
        val outbound = transactions.filter { it.direction == Direction.Outbound }
        if (outbound.isEmpty()) return MarkdownContent.empty

        return MarkdownContent.of(buildString {
            appendLine()
            appendLine("### Outbound")
            outbound.forEach { append(renderTransaction(it)) }
        })
    }
}
