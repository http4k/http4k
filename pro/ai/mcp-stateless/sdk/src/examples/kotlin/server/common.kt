/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package server

import org.http4k.ai.mcp.stateless.CompletionResponse
import org.http4k.ai.mcp.stateless.PromptResponse
import org.http4k.ai.mcp.stateless.ResourceHandler
import org.http4k.ai.mcp.stateless.ResourceResponse
import org.http4k.ai.mcp.stateless.ToolResponse
import org.http4k.ai.mcp.stateless.model.Content
import org.http4k.ai.mcp.stateless.model.McpUri
import org.http4k.ai.mcp.stateless.model.Message
import org.http4k.ai.mcp.stateless.model.Prompt
import org.http4k.ai.mcp.stateless.model.PromptName
import org.http4k.ai.mcp.stateless.model.Reference
import org.http4k.ai.mcp.stateless.model.Resource
import org.http4k.ai.mcp.stateless.model.ResourceName
import org.http4k.ai.mcp.stateless.model.ResourceUriTemplate
import org.http4k.ai.mcp.stateless.model.Tool
import org.http4k.ai.mcp.stateless.model.int
import org.http4k.ai.mcp.stateless.model.string
import org.http4k.ai.mcp.stateless.server.capability.PromptCapability
import org.http4k.ai.mcp.stateless.server.capability.ToolCapability
import org.http4k.ai.mcp.stateless.server.capability.capabilities
import org.http4k.ai.model.Role
import org.http4k.client.JavaHttpClient
import org.http4k.core.HttpHandler
import org.http4k.core.Method.GET
import org.http4k.core.Uri
import org.http4k.lens.int
import org.http4k.routing.stateless.bind
import org.jsoup.Jsoup

fun LinksOnPage(http: HttpHandler): ResourceHandler = {
    val htmlPage = http(org.http4k.core.Request(GET, Uri.of(it.uri.value)))

    val links = Jsoup.parse(htmlPage.bodyString())
        .allElements.toList()
        .filter { it.tagName() == "a" }
        .filter { it.hasAttr("href") }
        .map {
            Resource.Content.Text(
                it.text(),
                McpUri.of(it.attr("href"))
            )
        }
    ResourceResponse.Ok(links)
}

fun tools() = capabilities(
    liveWeatherTool(),
    reverseTool(),
    countingTool()
)

fun resources() = capabilities(
    staticResource(),
    templatedResource()
)

fun completions() = capabilities(
    Reference.Prompt("prompt2") bind {
        CompletionResponse.Ok(listOf("1", "2"))
    }
)

fun prompts() = capabilities(
    prompt1(),
    prompt2()
)

fun countingTool(): ToolCapability {
    val first = Tool.Arg.int().required("first")
    val second = Tool.Arg.int().required("second")
    return Tool("count", "description", first, second) bind {
        ToolResponse.Ok(listOf(Content.Text(first(it) + second(it))))
    }
}

fun reverseTool(): ToolCapability {
    val input = Tool.Arg.string().required("name")

    return Tool("reverse", "description", input) bind {
        ToolResponse.Ok(listOf(Content.Text(input(it).reversed())))
    }
}

fun liveWeatherTool(): ToolCapability {
    val input = Tool.Arg.string().required("city")

    return Tool(
        "weather",
        "checks the weather for a particular city. returns the format '<weather>, <temperature> degrees'",
        input
    ) bind {
        ToolResponse.Ok(listOf(Content.Text("Sunny and 100 degrees")))
    }
}

fun templatedResource() = Resource.Templated(
    ResourceUriTemplate.of("https://www.http4k.org/ecosystem/{+ecosystem}/"),
    ResourceName.of("HTTP4K ecosystem page"),
    "view ecosystem"
) bind LinksOnPage(JavaHttpClient())

fun staticResource() =
    Resource.Static(McpUri.of("https://www.http4k.org"), ResourceName.of("HTTP4K"), "description") bind LinksOnPage(
        JavaHttpClient()
    )

fun prompt1() = Prompt(PromptName.of("prompt1"), "description1") bind {
    PromptResponse.Ok(listOf(Message(Role.Assistant, Content.Text(it.toString()))), "description")
}

fun prompt2(): PromptCapability {
    val arg1 = Prompt.Arg.required("a1", "d1")
    val arg2 = Prompt.Arg.int().optional("a2", "d2")
    return Prompt(
        PromptName.of("prompt2"), "description1",
        arg1,
        arg2
    ) bind {
        PromptResponse.Ok(listOf(Message(Role.Assistant, Content.Text(arg1(it) + arg2(it)))), "description")
    }
}
