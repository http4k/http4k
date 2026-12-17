/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.connect.x402.model

import se.ansman.kotshi.JsonSerializable

@JsonSerializable
data class SettleResponse(
    val success: Boolean,
    val errorReason: String? = null,
    val transaction: TransactionHash? = null,
    val network: PaymentNetwork? = null,
    val payer: WalletAddress? = null
)
