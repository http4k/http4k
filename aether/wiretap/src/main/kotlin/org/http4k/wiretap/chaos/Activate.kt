/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.wiretap.chaos

import org.http4k.ai.mcp.ToolResponse
import org.http4k.ai.mcp.model.Content
import org.http4k.ai.mcp.model.Tool
import org.http4k.ai.mcp.model.enum
import org.http4k.ai.mcp.model.int
import org.http4k.ai.mcp.model.string
import org.http4k.ai.mcp.server.capability.ToolCapability
import org.http4k.chaos.ChaosEngine
import org.http4k.core.Body
import org.http4k.core.Method
import org.http4k.core.Method.POST
import org.http4k.core.Response
import org.http4k.core.Status
import org.http4k.core.Status.Companion.INTERNAL_SERVER_ERROR
import org.http4k.core.Status.Companion.OK
import org.http4k.datastar.Selector
import org.http4k.lens.Path
import org.http4k.lens.datastarElements
import org.http4k.lens.enum
import org.http4k.routing.bind
import org.http4k.template.DatastarElementRenderer
import org.http4k.template.TemplateRenderer
import org.http4k.wiretap.WiretapFunction
import org.http4k.wiretap.domain.ChaosConfig
import org.http4k.wiretap.domain.Direction
import org.http4k.wiretap.domain.Direction.Inbound
import org.http4k.wiretap.domain.Direction.Outbound
import org.http4k.wiretap.util.auto

val chaosConfigLens = Body.auto<ChaosConfigSignals>()

fun Activate(inboundChaos: ChaosEngine, outboundChaos: ChaosEngine) = object : WiretapFunction {
    private fun chaos(direction: Direction) =
        when (direction) {
            Inbound -> inboundChaos
            Outbound -> outboundChaos
        }

    override fun http(elements: DatastarElementRenderer, html: TemplateRenderer) =
        "/{direction}/activate" bind POST to { req ->
            val direction = Path.enum<Direction>().of("direction")(req)
            val config = chaosConfigLens(req).toChaosConfig()
            chaos(direction).enable(config.toStage())

            val view = ChaosStatusView(chaosStatus(inboundChaos, outboundChaos))
            Response(OK).datastarElements(
                elements(view),
                selector = Selector.of("#chaos-status")
            )
        }

    override fun mcp(): ToolCapability {
        val direction =
            Tool.Arg.enum<Direction>().required("direction", "Direction to apply chaos: Inbound or Outbound")
        val behaviour = Tool.Arg.string()
            .defaulted(
                "behaviour",
                "ReturnStatus",
                "Chaos behaviour: ReturnStatus, Latency, or NoBody (default: ReturnStatus)"
            )
        val statusCode = Tool.Arg.int().map({ Status(it, null) }, Status::code)
            .defaulted("status_code", INTERNAL_SERVER_ERROR, "HTTP status code to return (default: 500)")
        val trigger = Tool.Arg.string()
            .defaulted(
                "trigger",
                "Always",
                "Trigger type: Always, MatchRequest, PercentageBased, Once, Countdown, or Delay (default: Always)"
            )
        val percentage = Tool.Arg.int().optional("percentage", "Percentage for PercentageBased trigger (default: 50)")
        val delaySeconds = Tool.Arg.int()
            .optional("delay_seconds", "Seconds to delay before activating chaos for Delay trigger (default: 10)")
        val method =
            Tool.Arg.enum<Method>().optional("method", "Only apply chaos to requests matching this HTTP method")
        val path = Tool.Arg.string().optional("path", "Only apply chaos to requests matching this path substring")
        val host = Tool.Arg.string().optional("host", "Only apply chaos to requests matching this host substring")

        return Tool(
            "chaos_activate",
            "Enable chaos injection on inbound or outbound traffic",
            direction, behaviour, statusCode, trigger, percentage, delaySeconds, method, path, host
        ) bind {
            val chaos = chaos(direction(it))
            chaos.enable(
                ChaosConfig(
                    behaviour = behaviour(it),
                    statusCode = statusCode(it),
                    trigger = trigger(it),
                    percentage = percentage(it) ?: 50,
                    delaySeconds = delaySeconds(it) ?: 10,
                    method = method(it),
                    path = path(it),
                    host = host(it)
                ).toStage()
            )
            ToolResponse.Ok(listOf(Content.Text(chaos.toString())))
        }
    }
}
