/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 */
package org.http4k.storyboard.layout.slideshow

import org.http4k.storyboard.EndToEndContract
import org.http4k.storyboard.theme.acmeTheme

class EndToEndSlideshowAcmeTest : EndToEndContract(Slideshow(acmeTheme))
