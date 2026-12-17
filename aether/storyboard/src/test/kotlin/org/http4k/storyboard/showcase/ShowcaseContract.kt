/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.storyboard.showcase

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.containsSubstring
import org.http4k.storyboard.StoryFrame.Level.Context
import org.http4k.storyboard.StoryFrame.Level.Story
import org.http4k.storyboard.StoryLayout
import org.http4k.storyboard.Storyboard
import org.http4k.storyboard.frame.code
import org.http4k.storyboard.frame.frame
import org.http4k.storyboard.frame.html
import org.http4k.storyboard.frame.webDriver
import org.http4k.storyboard.junit.RenderStoryboard
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import org.openqa.selenium.By
import java.io.File

/**
 * Records one realistic journey through a small coffee shop, using every kind of frame, so the
 * rendered reports can be used as product screenshots.
 */
abstract class ShowcaseContract(layout: StoryLayout) {

    @JvmField
    @RegisterExtension
    val storyboard = RenderStoryboard(layout = layout)

    @Test
    fun `a customer orders a flat white`(storyboard: Storyboard) {
        val browser = storyboard.webDriver(coffeeShop(storyboard.otel))

        storyboard.frame("Ordering a coffee", Story) {
            notes = "One passing test, told as a story: browse, order, confirm."
            html(titleCard)
        }

        storyboard.chapter("How it fits together") {
            storyboard.frame("The request path", Context) {
                notes = "Each page calls the API, and the API talks to Postgres."
                html(requestPath)
            }
            storyboard.frame("The test behind this story", Context) {
                notes = "This is the whole test. Storyboard records the rest."
                code(File("src/test/resources/org/http4k/storyboard/showcase/OrderJourneyTest.kt"))
            }
        }

        storyboard.chapter("Browse the menu") {
            browser.get("http://localhost/")
            browser.snapshot("Today's menu", "Customers see the drinks that are in stock, read live from the database.")
        }

        storyboard.chapter("Place an order") {
            browser.findElement(By.id("order-flat-white")).click()
            browser.snapshot("Name for the cup", "The order form keeps it to one question.", Context)
            browser.findElement(By.id("name")).sendKeys("Ada")
            browser.findElement(By.id("place-order")).click()
            browser.snapshot("Order confirmed", "The ticket number comes back from the orders service.")
        }

        assertThat(browser.pageSource.orEmpty(), containsSubstring("Thanks, Ada!"))
    }
}

private const val titleCard = """
<style>
  body { margin: 0; font-family: -apple-system, 'Segoe UI', Helvetica, Arial, sans-serif; }
  .title { height: 100vh; display: flex; flex-direction: column; justify-content: center; padding: 0 72px;
           background: linear-gradient(135deg, #2b1d14, #5c3a22); color: #f6e7d6; }
  .eyebrow { font-size: 14px; letter-spacing: .2em; text-transform: uppercase; color: #e0a36b; }
  h1 { font-size: 56px; margin: 12px 0; letter-spacing: -0.02em; }
  p { font-size: 22px; opacity: .8; margin: 0; max-width: 680px; }
</style>
<div class="title">
  <div class="eyebrow">Bean &amp; Byte · Ordering</div>
  <h1>A customer orders a flat white</h1>
  <p>From the menu to a ticket on the bar, across the web app, the orders API and the database.</p>
</div>
"""

private const val requestPath = """
<style>.mermaid svg { max-height: 92vh; }</style>
<pre class="mermaid">
sequenceDiagram
    actor Customer
    participant Web as Web app
    participant API as Orders API
    participant DB as Postgres
    Customer->>Web: GET /
    Web->>API: GET /api/drinks
    API->>DB: SELECT drinks
    Customer->>Web: POST /order
    Web->>API: POST /api/orders
    API->>DB: INSERT orders
    API-->>Web: ticket A-042
    Web-->>Customer: Order confirmed
</pre>
"""
