/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.storyboard.showcase

import org.http4k.storyboard.Theme
import java.net.URLEncoder
import kotlin.text.Charsets.UTF_8

private const val cupLogo =
    """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64"><circle cx="32" cy="32" r="30" fill="#f6e7d6"/><path d="M18 26h24v10a12 12 0 0 1-24 0z" fill="#2b1d14"/><path d="M42 29h3a5 5 0 0 1 0 10h-4" fill="none" stroke="#2b1d14" stroke-width="3"/><path d="M26 14c-2 3 2 5 0 8M33 14c-2 3 2 5 0 8" fill="none" stroke="#c8763a" stroke-width="2.5" stroke-linecap="round"/></svg>"""

internal val beanAndByteTheme = Theme(
    brandName = "Bean & Byte Engineering",
    brandHref = "https://bean-and-byte.example",
    logoUrl = "data:image/svg+xml;charset=utf-8," + URLEncoder.encode(cupLogo, UTF_8).replace("+", "%20"),
    faviconLarge = "https://http4k.org/favicon-32.png",
    faviconSmall = "https://http4k.org/favicon-16.png",
    headerBackground = "linear-gradient(120deg, #2b1d14 0%, #5c3a22 55%, #c8763a 100%)",
    accentColor = "#c8763a",
    linkColor = "#8a4b22",
    textColor = "#2b1d14",
    textMutedColor = "#7a5a44",
    borderColor = "#eadccd",
    bgLight = "#faf6f1",
    bgHover = "#f1e6da",
    extraHeadHtml = ""
)
