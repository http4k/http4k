/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless

import org.http4k.ai.mcp.stateless.Option.Bar
import org.http4k.ai.mcp.stateless.Option.Baz
import org.http4k.ai.mcp.stateless.Option.Foo
import org.http4k.ai.mcp.stateless.model.Elicitation
import org.http4k.ai.mcp.stateless.model.Elicitation.Metadata.integer.Max
import org.http4k.ai.mcp.stateless.model.Elicitation.Metadata.integer.Min
import org.http4k.ai.mcp.stateless.model.Elicitation.Metadata.string.Format.Date
import org.http4k.ai.mcp.stateless.model.Elicitation.Metadata.string.MaxLength
import org.http4k.ai.mcp.stateless.model.Elicitation.Metadata.string.MinLength
import org.http4k.ai.mcp.stateless.model.Elicitation.Metadata.string.Pattern
import org.http4k.ai.mcp.stateless.model.ElicitationModel
import org.http4k.ai.mcp.stateless.model.boolean
import org.http4k.ai.mcp.stateless.model.enum
import org.http4k.ai.mcp.stateless.model.int
import org.http4k.ai.mcp.stateless.model.number
import org.http4k.ai.mcp.stateless.model.string
import org.http4k.ai.mcp.stateless.util.McpJson.pretty
import org.http4k.core.ContentType.Companion.APPLICATION_JSON
import org.http4k.format.stateless.auto
import org.http4k.testing.Approver
import org.http4k.testing.JsonApprovalTest
import org.http4k.testing.assertApproved
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(JsonApprovalTest::class)
class ElicitationRequestTest {

    @Test
    fun `can create schema from outputs`(approver: Approver) {
        val request = ElicitationRequest.Form(
            "foo",
            Elicitation.string().required(
                "reqStr", "title", "description",
                Date,
                MinLength(1),
                MaxLength(10),
                Pattern(Regex(".*"))
            ),
            Elicitation.int().optional(
                "optInt", "title", "description",
                Min(1),
                Max(100)
            ),
            Elicitation.boolean().defaulted(
                "defBool",
                true, "title", "description",
                Elicitation.Metadata.boolean.Default(true)
            ),
            Elicitation.number().optional("optNum", "title", "description"),
            Elicitation.enum<Option>().required(
                "enum", "title", "description",
                Elicitation.Metadata.EnumMapping(
                    mapOf(
                        Foo to "foo",
                        Bar to "bar",
                        Baz to "baz"
                    )
                )
            ),
        )
        approver.assertApproved(pretty(request.requestedSchema), APPLICATION_JSON)
    }

    @Test
    fun `can create schema from model`(approver: Approver) {
        val request = ElicitationRequest.Form(
            "foo",
            Elicitation.auto(BarFoo()).toLens("model", "description")
        )
        approver.assertApproved(pretty(request.requestedSchema), APPLICATION_JSON)
    }
}

class BarFoo : ElicitationModel() {
    var foo by string("foo", "the foo", null, MinLength(1), MaxLength(10))
}

enum class Option {
    Foo, Bar, Baz
}
