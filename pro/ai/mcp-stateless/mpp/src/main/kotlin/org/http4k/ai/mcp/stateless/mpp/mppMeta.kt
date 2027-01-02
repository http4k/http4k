/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.mpp

import org.http4k.ai.mcp.stateless.model.MetaField
import org.http4k.ai.mcp.stateless.util.auto
import org.http4k.connect.mpp.MppMoshi
import org.http4k.connect.mpp.model.Credential
import org.http4k.connect.mpp.model.Receipt
import org.http4k.lens.stateless.MetaKey

sealed interface MppPaymentCheck {
    data class Required(val challenges: List<org.http4k.connect.mpp.model.Challenge>) : MppPaymentCheck
    data object Free : MppPaymentCheck
}

fun MetaKey.mppCredential() = auto(MetaField<Credential>("org.paymentauth/credential"), MppMoshi)
fun MetaKey.mppReceipt() = auto(MetaField<Receipt>("org.paymentauth/receipt"), MppMoshi)
