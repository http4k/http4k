/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 */
package org.http4k.storyboard.util

import org.http4k.template.ViewModel

interface StoryboardViewModel : ViewModel {
    override fun template() = super.template() + ".ftl.html"
}
