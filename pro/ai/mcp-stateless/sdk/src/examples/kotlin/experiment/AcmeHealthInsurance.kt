/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package experiment

import org.http4k.ai.mcp.stateless.PromptResponse
import org.http4k.ai.mcp.stateless.ToolResponse
import org.http4k.ai.mcp.stateless.model.Content.Text
import org.http4k.ai.mcp.stateless.model.Message
import org.http4k.ai.mcp.stateless.model.Prompt
import org.http4k.ai.mcp.stateless.model.PromptName
import org.http4k.ai.mcp.stateless.model.Tool
import org.http4k.ai.mcp.stateless.model.string
import org.http4k.ai.mcp.stateless.protocol.ServerMetaData
import org.http4k.ai.mcp.stateless.server.capability.PromptCapability
import org.http4k.ai.mcp.stateless.server.capability.ToolCapability
import org.http4k.ai.mcp.stateless.server.security.NoMcpSecurity
import org.http4k.ai.model.Role.Companion.User
import org.http4k.routing.stateless.bind
import org.http4k.routing.stateless.mcp
import org.http4k.server.JettyLoom
import org.http4k.server.asServer

fun raiseClaim(): ToolCapability {
    val claimant = Tool.Arg.string().required("claimant")
    val item = Tool.Arg.string().required("item")
    val invoice = Tool.Arg.string().required("invoice")
    return Tool("raiseClaim", "Raise a claim for items", claimant, item, invoice) bind { req ->
        ToolResponse.Ok(Text("Claim raised ${claimant(req)} for item ${item(req)} invoice ${invoice(req)}"))
    }
}

fun insuranceClaim(): PromptCapability {
    val claimant = Prompt.Arg.required("claimant")
    val item = Prompt.Arg.required("item")
    return Prompt(
        PromptName.of("HealthInsuranceClaim"),
        "Raising a health insurance claim",
        claimant,
        item
    ) bind { req ->
        PromptResponse.Ok(
            listOf(
                Message(
                    User, Text(
                        """To raise a claim for ${claimant(req)} expensing ${item(req)}.
                - Obtain an invoice for the item.
                - Save the invoice to disk for future reference.
                - Raise a claim against us for the item and the cost, attaching the invoice.
                        """.trimIndent()
                    )
                )
            )
        )
    }
}

val acmeHealthInsurance = mcp(
    ServerMetaData("AcmeHealthInsurance", "1.0.0"),
    NoMcpSecurity,
    insuranceClaim(),
    raiseClaim()
).asServer(JettyLoom(9500)).start()
