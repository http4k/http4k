/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.x402

import dev.forkhandles.result4k.flatMap
import dev.forkhandles.result4k.map
import dev.forkhandles.result4k.recover
import org.http4k.ai.mcp.stateless.ToolFilter
import org.http4k.ai.mcp.stateless.ToolRequest
import org.http4k.ai.mcp.stateless.ToolResponse.Error
import org.http4k.ai.mcp.stateless.ToolResponse.Ok
import org.http4k.ai.mcp.stateless.model.Content.Text
import org.http4k.ai.mcp.stateless.x402.PaymentCheck.Free
import org.http4k.ai.mcp.stateless.x402.PaymentCheck.Required
import org.http4k.ai.mcp.stateless.x402.SettlementMode.SettleAfter
import org.http4k.ai.mcp.stateless.x402.SettlementMode.SettleBefore
import org.http4k.connect.x402.X402Facilitator
import org.http4k.connect.x402.X402Moshi
import org.http4k.connect.x402.action.Settle
import org.http4k.connect.x402.action.Verify
import org.http4k.connect.x402.model.PaymentPayload
import org.http4k.connect.x402.model.PaymentRequired
import org.http4k.connect.x402.model.PaymentRequirements
import org.http4k.lens.stateless.MetaKey

private val paymentLens = MetaKey.x402PaymentPayload().toLens()
private val settlementLens = MetaKey.x402Settled().toLens()

fun X402ToolFilter(
    facilitator: X402Facilitator,
    mode: SettlementMode = SettleBefore,
    resourceFor: ((ToolRequest) -> String)? = null,
    check: (ToolRequest) -> PaymentCheck
) = ToolFilter { next ->
    { request ->
        when (val result = check(request)) {
            is Free -> next(request)

            is Required -> {
                fun paymentRequiredError(message: String) = Error(
                    content = listOf(Text(X402Moshi.asFormatString(PaymentRequired(2, message, result.requirements)))),
                    structuredContent = X402Moshi.asJsonObject(PaymentRequired(2, message, result.requirements))
                )

                paymentLens(request.meta)?.let { payment ->
                    if (resourceFor != null && payment.resource != resourceFor(request)) {
                        paymentRequiredError("Payment not valid for this resource")
                    } else {
                        result.requirements.firstOrNull { it.scheme == payment.scheme && it.network == payment.network }
                            ?.let { matched ->
                                when (mode) {
                                    SettleBefore -> settleBefore(facilitator, payment, matched, next, request, ::paymentRequiredError)
                                    SettleAfter -> settleAfter(facilitator, payment, matched, next, request, ::paymentRequiredError)
                                }
                            } ?: paymentRequiredError("Unsupported payment scheme/network")
                    }
                } ?: paymentRequiredError("Payment required")
            }
        }
    }
}

private fun settleBefore(
    facilitator: X402Facilitator,
    payment: PaymentPayload,
    matched: PaymentRequirements,
    next: (ToolRequest) -> org.http4k.ai.mcp.stateless.ToolResponse,
    request: ToolRequest,
    paymentRequiredError: (String) -> Error
) = facilitator(Verify(payment, matched))
    .flatMap { facilitator(Settle(payment, matched)) }
    .map { settled ->
        when (val response = next(request)) {
            is Ok -> response.copy(meta = settlementLens(settled, response.meta))
            else -> response
        }
    }
    .recover { paymentRequiredError(it.message ?: "Payment failed") }

private fun settleAfter(
    facilitator: X402Facilitator,
    payment: PaymentPayload,
    matched: PaymentRequirements,
    next: (ToolRequest) -> org.http4k.ai.mcp.stateless.ToolResponse,
    request: ToolRequest,
    paymentRequiredError: (String) -> Error
) = facilitator(Verify(payment, matched))
    .map { next(request) }
    .flatMap { response ->
        facilitator(Settle(payment, matched))
            .map { settled ->
                when (response) {
                    is Ok -> response.copy(meta = settlementLens(settled, response.meta))
                    else -> response
                }
            }
    }
    .recover { paymentRequiredError(it.message ?: "Payment failed") }
