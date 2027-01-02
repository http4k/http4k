/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package agentic

import agentic.tools.person.PersonToolPack
import org.http4k.ai.mcp.stateless.model.McpEntity
import org.http4k.ai.mcp.stateless.protocol.ServerMetaData
import org.http4k.ai.mcp.stateless.protocol.Version
import org.http4k.ai.mcp.stateless.server.security.NoMcpSecurity
import org.http4k.core.PolyHandler
import org.http4k.routing.stateless.mcp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

fun david(): PolyHandler =
    mcp(
        ServerMetaData(McpEntity.of("David"), Version.of("0.0.1")),
        NoMcpSecurity,
        PersonToolPack("David", ::david)
    )

private fun david(yearMonth: YearMonth) =
    yearMonth.atDay(1).datesUntil(yearMonth.plusMonths(1).atDay(1)).toList()
        .associateWith { date ->
            when (date) {
                LocalDate.of(2025, 5, 9) -> listOf()

                // Free Friday
                LocalDate.of(2025, 5, 10) -> listOf()

                // Free Saturday
                else -> when (date.dayOfWeek) {
                    DayOfWeek.FRIDAY, DayOfWeek.SATURDAY -> listOf(
                        "19:00 - Dinner with friends",
                    )

                    else -> listOf(
                        "10:00 - Gym",
                        "14:00 - Coffee with Sarah",
                        "18:00 - Team call",
                    )
                }
            }
        }
