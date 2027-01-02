/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.conformance.server.tools

import org.http4k.ai.mcp.stateless.ElicitationRequest
import org.http4k.ai.mcp.stateless.ElicitationResponse
import org.http4k.ai.mcp.stateless.ToolResponse
import org.http4k.ai.mcp.stateless.ToolResponse.Error
import org.http4k.ai.mcp.stateless.ToolResponse.Ok
import org.http4k.ai.mcp.stateless.model.Elicitation
import org.http4k.ai.mcp.stateless.model.TaskSupport.optional
import org.http4k.ai.mcp.stateless.model.TaskSupport.required
import org.http4k.ai.mcp.stateless.model.Tool
import org.http4k.ai.mcp.stateless.model.int
import org.http4k.ai.mcp.stateless.model.string
import org.http4k.ai.mcp.stateless.server.capability.then
import org.http4k.ai.mcp.stateless.server.extension.McpTasks
import org.http4k.routing.stateless.bind

fun taskTool(tasks: McpTasks) = tasks.asTask(optional)
    .then(Tool("test_task_tool", "test_task_tool") bind { tasks.run(it) { Ok("task complete") } })

fun taskInputRequiredTool(tasks: McpTasks) = tasks.asTask(optional)
    .then(Tool("test_task_input_required_tool", "test_task_input_required_tool") bind {
        tasks.run(it) { req ->
            when (val answer = req.inputResponses["user_name"]) {
                is ElicitationResponse.Ok -> Ok("Hello, ${answer.content}")

                else -> ToolResponse.InputRequired(
                    mapOf("user_name" to ElicitationRequest.Form("What is your name?", elicitationSchema("name")))
                )
            }
        }
    })

fun toolWithTaskTool(tasks: McpTasks) = tasks.asTask(required)
    .then(Tool("test_tool_with_task", "test_tool_with_task") bind { req ->
        when (val answer = req.inputResponses["user_name"]) {
            is ElicitationResponse.Ok -> tasks.run(req) { Ok("Hello, ${userName(answer)}!") }
            else -> ToolResponse.InputRequired(mapOf("user_name" to ElicitationRequest.Form("What is your name?", userName)))
        }
    })

private val userName = Elicitation.string().required("name", "Name", "your name")

private val name = Tool.Arg.string().required("name", "who to greet")
private val seconds = Tool.Arg.int().required("seconds", "how long to work before answering")
private val label = Tool.Arg.string().optional("label", "a tag for the run")

// optional: the header-validation scenario calls the first listed tool, which this is, with no arguments
private val filename = Tool.Arg.string().optional("filename", "the file to delete")

fun greetTool() = Tool("greet", "Greets someone, synchronously", name) bind { Ok("Hello, ${name(it)}!") }

fun slowComputeTool(tasks: McpTasks) = tasks.asTask(optional)
    .then(Tool("slow_compute", "Works for a number of seconds, then answers", seconds, label) bind {
        tasks.run(it) { req ->
            Thread.sleep(seconds(req) * 1000L)
            Ok("computed ${label(req).orEmpty()}")
        }
    })

fun failingJobTool(tasks: McpTasks) = tasks.asTask(required)
    .then(Tool("failing_job", "Fails with a tool execution error") bind {
        tasks.run(it) {
            Thread.sleep(1000)
            Error("the job failed")
        }
    })

fun protocolErrorJobTool(tasks: McpTasks) = tasks.asTask(optional)
    .then(Tool("protocol_error_job", "Fails with a protocol error") bind { tasks.run(it) { error("the job broke") } })

fun confirmDeleteTool(tasks: McpTasks) = tasks.asTask(optional)
    .then(Tool("confirm_delete", "Asks for confirmation, then deletes a file", filename) bind {
        tasks.run(it) { req ->
            when (req.inputResponses["confirm"]) {
                is ElicitationResponse.Ok -> Ok("deleted ${filename(req).orEmpty()}")

                else -> ToolResponse.InputRequired(
                    mapOf("confirm" to ElicitationRequest.Form("Delete ${filename(req) ?: "the file"}?", elicitationSchema("confirm", "boolean")))
                )
            }
        }
    })

fun multiInputTool(tasks: McpTasks) = tasks.asTask(optional)
    .then(Tool("multi_input", "Asks for two inputs at once") bind {
        tasks.run(it) { req ->
            val pending = listOf("first", "second").filter { key -> req.inputResponses[key] !is ElicitationResponse.Ok }
            when {
                pending.isEmpty() -> Ok("both inputs received")

                else -> ToolResponse.InputRequired(
                    pending.associateWith { key -> ElicitationRequest.Form("Provide the $key input", elicitationSchema("name")) }
                )
            }
        }
    })
