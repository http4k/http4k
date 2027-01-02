/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.lens.stateless

import org.http4k.ai.mcp.stateless.model.Meta
import org.http4k.lens.LensInjectorExtractor

class MetaKeyLens<FINAL>(
    private val getFn: (Meta) -> FINAL,
    private val setFn: (FINAL, Meta) -> Meta
) : LensInjectorExtractor<Meta, FINAL> {
    override fun invoke(target: Meta): FINAL = getFn(target)

    @Suppress("UNCHECKED_CAST")
    override fun <R : Meta> invoke(value: FINAL, target: R): R = setFn(value, target) as R
}
