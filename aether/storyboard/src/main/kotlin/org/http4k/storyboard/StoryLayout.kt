/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.storyboard

/**
 * Page-level arrangement of a [Story]'s frames into an HTML document.
 */
fun interface StoryLayout {
    fun render(story: Story): String
}
