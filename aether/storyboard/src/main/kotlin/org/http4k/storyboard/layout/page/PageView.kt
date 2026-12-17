/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.storyboard.layout.page

import org.http4k.storyboard.Theme
import org.http4k.storyboard.util.StoryboardViewModel

data class PageView(
    val theme: Theme,
    val pageTitle: String,
    val heading: String,
    val series: String?,
    val defaultMode: String,
    val sections: List<SectionView>,
    val framesJson: String
) : StoryboardViewModel
