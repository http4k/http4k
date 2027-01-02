/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package experiment

import org.http4k.ai.mcp.stateless.ResourceResponse
import org.http4k.ai.mcp.stateless.ToolRequest
import org.http4k.ai.mcp.stateless.ToolResponse
import org.http4k.ai.mcp.stateless.model.Content
import org.http4k.ai.mcp.stateless.model.McpUri
import org.http4k.ai.mcp.stateless.model.Resource
import org.http4k.ai.mcp.stateless.model.ResourceName
import org.http4k.ai.mcp.stateless.model.Tool
import org.http4k.ai.mcp.stateless.model.int
import org.http4k.ai.mcp.stateless.protocol.McpException
import org.http4k.ai.mcp.stateless.protocol.ServerMetaData
import org.http4k.ai.mcp.stateless.server.capability.ToolCapability
import org.http4k.ai.mcp.stateless.server.security.NoMcpSecurity
import org.http4k.connect.model.MimeType
import org.http4k.core.ContentType.Companion.APPLICATION_JSON
import org.http4k.jsonrpc.ErrorMessage.Companion.InvalidRequest
import org.http4k.routing.stateless.bind
import org.http4k.routing.stateless.mcp
import org.http4k.server.JettyLoom
import org.http4k.server.asServer

fun getPurchases() = Resource.Static(McpUri.of("purchases://david"), ResourceName.of("DavidPurchases"), "List of purchases for David",
    MimeType.of(APPLICATION_JSON)
) bind { req ->
    ResourceResponse.Ok(
        listOf(
            Resource.Content.Text(
                when (req.uri.value.substringAfter("purchases://")) {
                    "david" -> """[{"name": "contact lenses","invoice-id":1, "cost": "£50"}]"""
                    else -> """[]]"""
                },
                McpUri.of("purchases://invoices/contacts"),
                MimeType.of(APPLICATION_JSON)
            )
        )
    )
}

fun getInvoiceForPurchase(): ToolCapability {
    val invoiceId = Tool.Arg.int().required("invoice-id", "invoice id")
    return Tool(
        "getInvoiceForPurchase",
        "Get invoice for a purchase",
        invoiceId
    ) bind { req: ToolRequest ->
        when (invoiceId(req)) {
            1 -> ToolResponse.Ok(Content.Text("A receipt for some contact lenses"))
            else -> throw McpException(InvalidRequest)
        }
    }
}

val congoDotCom = mcp(
    ServerMetaData("CongoDotCom", "1.0.0"),
    NoMcpSecurity,
    getPurchases(),
    getInvoiceForPurchase()
).asServer(JettyLoom(8500)).start()
