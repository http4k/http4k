/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.connect.mpp

import dev.forkhandles.result4k.Result
import org.http4k.connect.RemoteFailure
import org.http4k.connect.mpp.model.Challenge
import org.http4k.connect.mpp.model.Credential
import org.http4k.connect.mpp.model.Receipt

fun interface MppVerifier {
    fun verify(expected: Challenge, credential: Credential): Result<Receipt, RemoteFailure>
}
