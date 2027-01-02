/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.model

import dev.forkhandles.values.LocalDateValue
import dev.forkhandles.values.LocalDateValueFactory
import org.http4k.ai.mcp.stateless.ElicitationResponse.Ok
import org.http4k.ai.mcp.stateless.model.Elicitation.Metadata.EnumMapping
import org.http4k.ai.mcp.stateless.model.Elicitation.Metadata.boolean.Default
import org.http4k.ai.mcp.stateless.model.Elicitation.Metadata.integer.Max
import org.http4k.ai.mcp.stateless.model.Elicitation.Metadata.integer.Min
import org.http4k.ai.mcp.stateless.model.Elicitation.Metadata.string.Format.Date
import org.http4k.ai.mcp.stateless.model.Elicitation.Metadata.string.MaxLength
import org.http4k.ai.mcp.stateless.model.Elicitation.Metadata.string.MinLength
import org.http4k.ai.mcp.stateless.model.Elicitation.Metadata.string.Pattern
import org.http4k.ai.mcp.stateless.model.ElicitationTest.FooBar.BAR
import org.http4k.ai.mcp.stateless.model.ElicitationTest.FooBar.FOO
import org.http4k.ai.mcp.stateless.util.McpJson.asFormatString
import org.http4k.core.ContentType.Companion.APPLICATION_JSON
import org.http4k.testing.Approver
import org.http4k.testing.JsonApprovalTest
import org.http4k.testing.assertApproved
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import java.time.LocalDate

@ExtendWith(JsonApprovalTest::class)
class ElicitationTest {

    @Test
    fun `string to schema`(approver: Approver) {
        approver.approve(
            Elicitation.string().required(
                "name", "title", "description",
                Date,
                MinLength(1),
                MaxLength(10),
                Pattern(Regex(".*"))
            )
        )
    }

    @Test
    fun `int to schema`(approver: Approver) {
        approver.approve(
            Elicitation.int().required(
                "name", "title", "description",
                Min(1),
                Max(100),
            )
        )
    }

    class Foo private constructor(value: LocalDate) : LocalDateValue(value) {
        companion object : LocalDateValueFactory<Foo>(ElicitationTest::Foo)
    }

    @Test
    fun `value to schema`(approver: Approver) {
        approver.approve(Elicitation.value(Foo).required("name", "title", "description"))
    }

    @Test
    fun `boolean to schema`(approver: Approver) {
        approver.approve(
            Elicitation.boolean().defaulted(
                "name",
                true,
                "title", "description",
                Default(true),
            )
        )
    }

    enum class FooBar {
        FOO, BAR
    }

    @Test
    fun `enum to schema`(approver: Approver) {
        approver.approve(
            Elicitation.enum<FooBar>().required(
                "name", "title", "description",
                EnumMapping(mapOf(FOO to "Foo description", BAR to "Bar description"), BAR)
            )
        )
    }

    @Test
    fun `enums to schema`(approver: Approver) {
        approver.approve(
            Elicitation.enums<FooBar>().required(
                "name", "title", "description",
                Elicitation.Metadata.EnumMappings(
                    mapOf(FOO to "Foo description", BAR to "Bar description"),
                    listOf(BAR)
                )
            )
        )
    }

    private fun Approver.approve(lens: McpCapabilityLens<Ok, *>) {
        assertApproved(asFormatString(lens.toSchema()), APPLICATION_JSON)
    }
}
