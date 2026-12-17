/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.wiretap.traffic

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.core.HttpTransaction
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.NOT_FOUND
import org.http4k.core.Status.Companion.OK
import org.http4k.testing.Approver
import org.http4k.wiretap.HttpWiretapFunctionContract
import org.http4k.wiretap.McpWiretapFunctionContract
import org.http4k.wiretap.domain.Direction.Inbound
import org.http4k.wiretap.domain.TransactionStore
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant

class ExportHarTest : HttpWiretapFunctionContract, McpWiretapFunctionContract {

    override val toolName = "export_har"

    private val store = TransactionStore.InMemory()

    override val function = ExportHar(store)

    private fun record() = store.record(
        HttpTransaction(Request(GET, "/test"), Response(OK), Duration.ofMillis(10), start = Instant.EPOCH),
        Inbound
    )

    @Test
    fun `http exports HAR for transaction`(approver: Approver) {
        val txId = record()
        approver.assertApproved(httpClient()(Request(GET, "/$txId/har")))
    }

    @Test
    fun `http returns 404 for unknown id`() {
        val response = httpClient()(Request(GET, "/999/har"))
        assertThat(response.status, equalTo(NOT_FOUND))
    }

    @Test
    fun `mcp exports HAR for transaction`(approver: Approver) {
        val txId = record()
        approver.assertToolResponse(mapOf("id" to txId.value))
    }

    @Test
    fun `mcp returns error for unknown id`(approver: Approver) {
        approver.assertToolResponse(mapOf("id" to 999L))
    }
}
