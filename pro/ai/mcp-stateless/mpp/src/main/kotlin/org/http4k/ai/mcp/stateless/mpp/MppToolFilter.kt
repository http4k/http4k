/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.mpp

import dev.forkhandles.result4k.map
import dev.forkhandles.result4k.recover
import org.http4k.ai.mcp.stateless.ToolFilter
import org.http4k.ai.mcp.stateless.ToolRequest
import org.http4k.ai.mcp.stateless.ToolResponse.Error
import org.http4k.ai.mcp.stateless.ToolResponse.Ok
import org.http4k.ai.mcp.stateless.model.Content.Text
import org.http4k.ai.mcp.stateless.mpp.MppPaymentCheck.Free
import org.http4k.ai.mcp.stateless.mpp.MppPaymentCheck.Required
import org.http4k.connect.mpp.MppMoshi
import org.http4k.connect.mpp.MppVerifier
import org.http4k.connect.mpp.model.Challenge
import org.http4k.connect.mpp.model.bindsTo
import org.http4k.lens.stateless.MetaKey

private val credentialLens = MetaKey.mppCredential().toLens()
private val receiptLens = MetaKey.mppReceipt().toLens()

fun MppToolFilter(
    verifier: MppVerifier,
    check: (ToolRequest) -> MppPaymentCheck
) = ToolFilter { next ->
    { request ->
        when (val result = check(request)) {
            is Free -> next(request)

            is Required -> {
                fun paymentRequiredError(challenges: List<Challenge>, message: String) = Error(
                    content = listOf(Text(message)),
                    structuredContent = MppMoshi.asJsonObject(mapOf("challenges" to challenges))
                )

                credentialLens(request.meta)?.let { credential ->
                    result.challenges.firstOrNull { credential.challenge.bindsTo(it) }?.let { expected ->
                        verifier.verify(expected, credential)
                            .map { receipt ->
                                when (val response = next(request)) {
                                    is Ok -> response.copy(meta = receiptLens(receipt, response.meta))
                                    else -> response
                                }
                            }
                            .recover { paymentRequiredError(result.challenges, it.message ?: "Verification failed") }
                    } ?: paymentRequiredError(result.challenges, "Payment not valid for challenge")
                } ?: paymentRequiredError(result.challenges, "Payment required")
            }
        }
    }
}
