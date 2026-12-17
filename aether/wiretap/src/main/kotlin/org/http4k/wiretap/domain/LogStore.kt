/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.wiretap.domain

import io.opentelemetry.sdk.logs.data.LogRecordData
import java.util.concurrent.ConcurrentLinkedDeque

interface LogStore {
    fun record(log: LogRecordData)
    fun forTrace(traceId: OtelTraceId): List<LogRecordData>

    companion object {
        fun InMemory(maxLogs: Int = 5000) = object : LogStore {
            private val logs = ConcurrentLinkedDeque<LogRecordData>()

            override fun record(log: LogRecordData) {
                logs.addFirst(log)
                while (logs.size > maxLogs) {
                    logs.removeLast()
                }
            }

            override fun forTrace(traceId: OtelTraceId): List<LogRecordData> =
                logs.filter { it.spanContext.traceId == traceId.value }
        }
    }
}
