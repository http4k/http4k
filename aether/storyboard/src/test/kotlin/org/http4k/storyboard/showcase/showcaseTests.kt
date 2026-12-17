/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.storyboard.showcase

import org.http4k.storyboard.layout.page.Page
import org.http4k.storyboard.layout.slideshow.Slideshow

class ShowcaseSlideshowTest : ShowcaseContract(Slideshow())

class ShowcaseThemedSlideshowTest : ShowcaseContract(Slideshow(beanAndByteTheme))

class ShowcasePageTest : ShowcaseContract(Page())
