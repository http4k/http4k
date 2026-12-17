/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.verify

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.junit.jupiter.api.Test

class PluginVersionTest {
    @Test
    fun `the plugin's version is read from its jar's name`() {
        assertThat(pluginVersion("http4k-verify-6.68.0.1-ee.jar"), equalTo("6.68.0.1-ee"))
    }
}
