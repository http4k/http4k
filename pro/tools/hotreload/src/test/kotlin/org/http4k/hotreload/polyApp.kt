/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.hotreload

import org.http4k.hotreload.ProjectCompiler.Companion.Gradle
import org.http4k.server.Helidon

fun main() {
    HotReloadServer.poly<ExamplePolyApp>(
        serverConfig = Helidon(8000),
        watcher = ProjectCompilingPathWatcher(Gradle(":http4k-incubator:compileTestKotlin"))
    ).start()
}
