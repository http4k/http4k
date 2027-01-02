/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package agentic.tools.restaurant

import org.http4k.ai.mcp.stateless.ToolResponse
import org.http4k.ai.mcp.stateless.model.Content
import org.http4k.ai.mcp.stateless.model.Tool
import org.http4k.ai.mcp.stateless.model.int
import org.http4k.ai.mcp.stateless.model.localDate
import org.http4k.ai.mcp.stateless.server.capability.ToolCapability
import org.http4k.routing.stateless.bind
import java.time.LocalDate

fun RestaurantAvailability(name: String): ToolCapability {
    val dateArg = Tool.Arg.localDate().required("date", "date in format yyyy-mm-dd")
    val peopleArg = Tool.Arg.int().required("people", "how many people are in the party")

    return Tool(
        "${name.filter { it.isLetterOrDigit() }}_availability",
        "for restaurant $name, provides a list of available slots for a given number of people on a specified date",
        dateArg,
        peopleArg
    ) bind { req ->
        val date = dateArg(req)
        val people = peopleArg(req)

        val slots = when {
            date == LocalDate.of(2025, 5, 10) -> listOf(
                Content.Text("18:00 - Available for $people people"),
                Content.Text("19:00 - Available for $people people"),
                Content.Text("20:00 - Available for $people people")
            )

            date.dayOfWeek == java.time.DayOfWeek.FRIDAY || date.dayOfWeek == java.time.DayOfWeek.SATURDAY -> listOf( // Limited availability
                Content.Text("18:00 - Fully booked"),
                Content.Text("19:00 - Fully booked"),
                Content.Text("20:00 - Fully booked")
            )

            else -> listOf( // Regular availability
                Content.Text("12:00 - Available for $people people"),
                Content.Text("13:00 - Available for $people people"),
                Content.Text("19:00 - Available for $people people")
            )
        }

        ToolResponse.Ok(slots)
    }
}
