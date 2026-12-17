/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.storyboard.otel

import io.opentelemetry.sdk.trace.data.SpanData
import java.util.concurrent.ConcurrentLinkedQueue

class SpanSnapshotStore {
    private val recorded = ConcurrentLinkedQueue<SpanSnapshot>()

    fun record(span: SpanData) {
        recorded += span.toSnapshot()
    }

    val snapshots: List<SpanSnapshot> get() = recorded.toList()
}
