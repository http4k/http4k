/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.connect.x402

import org.http4k.chaos.ChaoticHttpHandler
import org.http4k.chaos.start
import org.http4k.connect.x402.X402Moshi.json
import org.http4k.connect.x402.model.FacilitatorRequest
import org.http4k.connect.x402.model.PaymentNetwork
import org.http4k.connect.x402.model.PaymentScheme
import org.http4k.connect.x402.model.SettleResponse
import org.http4k.connect.x402.model.SupportedKind
import org.http4k.connect.x402.model.SupportedResponse
import org.http4k.connect.x402.model.TransactionHash
import org.http4k.connect.x402.model.VerifyResponse
import org.http4k.connect.x402.model.WalletAddress
import org.http4k.core.Method.GET
import org.http4k.core.Method.POST
import org.http4k.core.Response
import org.http4k.core.Status.Companion.OK
import org.http4k.core.Uri
import org.http4k.routing.bind
import org.http4k.routing.routes

class FakeX402Facilitator(
    private val supportedSchemes: List<SupportedKind> = listOf(
        SupportedKind(PaymentScheme.of("exact"), listOf(PaymentNetwork.of("base-sepolia")))
    ),
) : ChaoticHttpHandler() {

    var verifyFailureWhen = { _: FacilitatorRequest -> false }
    var settleFailureWhen = { _: FacilitatorRequest -> false }

    private fun isSupported(req: FacilitatorRequest) =
        supportedSchemes.any { it.scheme == req.payload.scheme && req.payload.network in it.networks }

    override val app = routes(
        "/verify" bind POST to {
            val req = it.json<FacilitatorRequest>()
            Response(OK).json(
                if (isSupported(req)) {
                    VerifyResponse(isValid = true, payer = WalletAddress.of("0xpayer"))
                } else if (verifyFailureWhen(req)) {
                    VerifyResponse(isValid = false, invalidReason = "Verify failed")
                } else {
                    VerifyResponse(isValid = false, invalidReason = "Unsupported scheme/network")
                }
            )
        },
        "/settle" bind POST to {
            val req = it.json<FacilitatorRequest>()
            Response(OK).json(
                when {
                    !isSupported(req) -> SettleResponse(success = false, errorReason = "Unsupported scheme/network")

                    settleFailureWhen(req) -> SettleResponse(success = false, errorReason = "Settlement failed")

                    else -> SettleResponse(
                        success = true,
                        transaction = TransactionHash.of("0xtx"),
                        network = PaymentNetwork.of("base-sepolia"),
                        payer = WalletAddress.of("0xpayer")
                    )
                }
            )
        },
        "/supported" bind GET to {
            Response(OK).json(SupportedResponse(x402Version = 2, kinds = supportedSchemes))
        }
    )

    fun client() = X402Facilitator.Http(Uri.of(""), app)
}

fun main() {
    FakeX402Facilitator().start()
}
