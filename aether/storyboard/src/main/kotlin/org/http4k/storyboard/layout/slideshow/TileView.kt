/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 */
package org.http4k.storyboard.layout.slideshow

data class TileView(
    val index: Int,
    val title: String,
    val level: String,
    val boundary: ChapterBoundaryView? = null
)
