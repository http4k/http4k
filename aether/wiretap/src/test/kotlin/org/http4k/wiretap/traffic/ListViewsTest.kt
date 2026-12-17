/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.wiretap.traffic

import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.testing.Approver
import org.http4k.wiretap.HttpWiretapFunctionContract
import org.http4k.wiretap.McpWiretapFunctionContract
import org.http4k.wiretap.domain.ViewStore
import org.junit.jupiter.api.Test

class ListViewsTest : HttpWiretapFunctionContract, McpWiretapFunctionContract {

    override val toolName = "list_views"

    private val views = ViewStore.InMemory()

    override val function = ListViews(views)

    @Test
    fun `http lists views`(approver: Approver) {
        approver.assertApproved(httpClient()(Request(GET, "/views")))
    }

    @Test
    fun `mcp lists views`(approver: Approver) {
        approver.assertToolResponse(emptyMap())
    }
}
