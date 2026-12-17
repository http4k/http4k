/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.storyboard.util

import org.http4k.template.ViewModel

interface StoryboardViewModel : ViewModel {
    override fun template() = super.template() + ".ftl.html"
}
