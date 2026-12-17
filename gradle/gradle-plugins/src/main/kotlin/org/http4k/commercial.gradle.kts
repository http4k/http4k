package org.http4k


import org.http4k.internal.ModuleLicense
import org.http4k.internal.applyLicense

extra.set("license", ModuleLicense.Http4kCommercial)

group = "org.http4k.pro"

plugins {
    id("org.http4k.internal.module")
    id("org.http4k.api-docs")
}

spotless {
    kotlin {
        licenseHeader(
            """
            /*
             * Copyright (c) 2025-present http4k Ltd. All rights reserved.
             * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
             * SPDX-License-Identifier: ${ModuleLicense.Http4kCommercial.spdxExpression}
             */
            """.trimIndent()
        )
    }
}

applyLicense(ModuleLicense.Http4kCommercial)
