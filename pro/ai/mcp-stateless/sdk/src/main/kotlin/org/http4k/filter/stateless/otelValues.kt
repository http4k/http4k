/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.filter.stateless

import io.opentelemetry.api.common.Value
import org.http4k.format.MoshiArray
import org.http4k.format.MoshiBoolean
import org.http4k.format.MoshiDecimal
import org.http4k.format.MoshiInteger
import org.http4k.format.MoshiLong
import org.http4k.format.MoshiNode
import org.http4k.format.MoshiNull
import org.http4k.format.MoshiObject
import org.http4k.format.MoshiString

internal fun MoshiNode.toOtelValue(): Value<*> = when (this) {
    is MoshiObject -> Value.of(attributes.mapValues { it.value.toOtelValue() })
    is MoshiArray -> Value.of(elements.map { it.toOtelValue() })
    is MoshiString -> Value.of(value)
    is MoshiInteger -> Value.of(value.toLong())
    is MoshiLong -> Value.of(value)
    is MoshiDecimal -> Value.of(value)
    is MoshiBoolean -> Value.of(value)
    MoshiNull -> Value.empty()
}
