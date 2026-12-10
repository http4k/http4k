/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 */
package org.http4k.storyboard

import org.http4k.storyboard.otel.SpanSnapshot

data class EventContext(val span: SpanSnapshot, val event: SpanSnapshot.Event)
