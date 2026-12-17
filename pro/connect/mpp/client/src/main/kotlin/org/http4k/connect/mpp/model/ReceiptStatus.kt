/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.connect.mpp.model

import dev.forkhandles.values.NonBlankStringValueFactory
import dev.forkhandles.values.StringValue

class ReceiptStatus private constructor(value: String) : StringValue(value) {
    companion object : NonBlankStringValueFactory<ReceiptStatus>(::ReceiptStatus) {
        val success = ReceiptStatus.of("success")
    }
}
