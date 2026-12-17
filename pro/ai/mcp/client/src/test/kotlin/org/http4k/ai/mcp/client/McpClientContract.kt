/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.client

import com.natpryce.hamkrest.absent
import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import com.natpryce.hamkrest.isA
import com.natpryce.hamkrest.present
import dev.forkhandles.result4k.orThrow
import dev.forkhandles.result4k.valueOrNull
import org.http4k.ai.mcp.CompletionRequest
import org.http4k.ai.mcp.CompletionResponse
import org.http4k.ai.mcp.PromptRequest
import org.http4k.ai.mcp.PromptResponse
import org.http4k.ai.mcp.ResourceRequest
import org.http4k.ai.mcp.ResourceResponse
import org.http4k.ai.mcp.ToolRequest
import org.http4k.ai.mcp.ToolResponse
import org.http4k.ai.mcp.coerce
import org.http4k.ai.mcp.model.CompletionArgument
import org.http4k.ai.mcp.model.Content
import org.http4k.ai.mcp.model.ElicitationId
import org.http4k.ai.mcp.model.McpEntity
import org.http4k.ai.mcp.model.Message
import org.http4k.ai.mcp.model.Meta
import org.http4k.ai.mcp.model.Prompt
import org.http4k.ai.mcp.model.PromptName
import org.http4k.ai.mcp.model.Reference
import org.http4k.ai.mcp.model.Resource
import org.http4k.ai.mcp.model.ResourceName
import org.http4k.ai.mcp.model.ResourceUriTemplate
import org.http4k.ai.mcp.model.Task
import org.http4k.ai.mcp.model.TaskId
import org.http4k.ai.mcp.model.TaskStatus
import org.http4k.ai.mcp.model.Tool
import org.http4k.ai.mcp.model.string
import org.http4k.ai.mcp.protocol.ServerMetaData
import org.http4k.ai.mcp.protocol.Version
import org.http4k.ai.mcp.protocol.messages.McpElicitations
import org.http4k.ai.mcp.protocol.messages.McpPrompt
import org.http4k.ai.mcp.protocol.messages.McpResource
import org.http4k.ai.mcp.protocol.messages.McpTool
import org.http4k.ai.mcp.server.capability.SimpleInitializeHandler
import org.http4k.ai.mcp.server.capability.completions
import org.http4k.ai.mcp.server.capability.initializer
import org.http4k.ai.mcp.server.capability.prompts
import org.http4k.ai.mcp.server.capability.resources
import org.http4k.ai.mcp.server.capability.tasks
import org.http4k.ai.mcp.server.capability.tools
import org.http4k.ai.mcp.server.protocol.Completions
import org.http4k.ai.mcp.server.protocol.McpProtocol
import org.http4k.ai.mcp.server.protocol.Prompts
import org.http4k.ai.mcp.server.protocol.Resources
import org.http4k.ai.mcp.server.protocol.Session
import org.http4k.ai.mcp.server.protocol.Sessions
import org.http4k.ai.mcp.server.protocol.Tasks
import org.http4k.ai.mcp.server.protocol.Tools
import org.http4k.ai.mcp.server.sessions.SessionEventStore.Companion.InMemory
import org.http4k.ai.mcp.server.sessions.SessionEventTracking
import org.http4k.ai.mcp.server.sessions.SessionProvider
import org.http4k.ai.mcp.util.McpJson.auto
import org.http4k.ai.mcp.util.McpJson.obj
import org.http4k.ai.mcp.util.McpJson.string
import org.http4k.ai.model.Role.Companion.Assistant
import org.http4k.ai.model.ToolName
import org.http4k.core.PolyHandler
import org.http4k.core.Uri
import org.http4k.lens.MetaKey
import org.http4k.lens.progressToken
import org.http4k.lens.with
import org.http4k.routing.bind
import org.http4k.server.Jetty
import org.http4k.server.asServer
import org.http4k.util.PortBasedTest
import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.Random
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit.SECONDS

abstract class McpClientContract<T> : PortBasedTest {

    val clientName get() = McpEntity.of("foobar")

    abstract val doesNotifications: Boolean

    open val storesHistory = true

    abstract fun clientSessions(): Sessions<T>

    val sessionEventStore = InMemory(100)
    val sessionEventTracking = SessionEventTracking.InMemory()
    val sessionProvider = SessionProvider.Random(Random(0))

    fun withMcpServer(
        tools: Tools = tools(),
        resources: Resources = resources(),
        prompts: Prompts = prompts(),
        completions: Completions = completions(),
        tasks: Tasks = tasks(),
        test: McpClient.() -> Unit
    ) {
        val protocol = McpProtocol(
            clientSessions(),
            initializer(SimpleInitializeHandler(ServerMetaData(McpEntity.of("David"), Version.of("0.0.1")))),
            tools = tools,
            resources = resources,
            tasks = tasks,
            prompts = prompts,
            completions = completions
        )

        val server = toPolyHandler(protocol).asServer(Jetty(0)).start()
        val mcpClient = clientFor(server.port())

        try {
            mcpClient.start()
            mcpClient.test()
        } finally {
            mcpClient.stop()
            server.stop()
        }
    }

    data class FooBar(val foo: String)

    @Test
    fun `traffic is stored in the session event store`() {
        withMcpServer {
            tools().list()
            prompts().list()
            resources().list()

            assertThat(sessionEventStore.read(Session(sessionId), null).toList().isNotEmpty(), equalTo(storesHistory))
        }
    }

    @Test
    fun `can list and get prompts`() {
        val prompts = prompts(
            Prompt(PromptName.of("prompt"), "description1") bind {
                PromptResponse.Ok(listOf(Message(Assistant, Content.Text(it.toString()))), "description")
            }
        )

        withMcpServer(prompts = prompts) {
            assertThat(prompts().list().coerce<List<McpPrompt>>().size, equalTo(1))
            assertThat(
                prompts().get(PromptName.of("prompt"), PromptRequest(mapOf("a1" to "foo")))
                    .coerce<PromptResponse.Ok>().description,
                equalTo("description")
            )
        }
    }

    @Test
    fun `can list and read resources`() {
        val resources = resources(
            Resource.Static(
                Uri.of("https://http4k.org"),
                ResourceName.of("HTTP4K"),
                "description"
            ) bind {
                ResourceResponse.Ok(listOf(Resource.Content.Text("foo", Uri.of(""))))
            },
            Resource.Templated(
                ResourceUriTemplate.of("https://http4k.org"),
                ResourceName.of("HTTP4K"),
                "templated resource"
            ) bind {
                ResourceResponse.Ok(listOf(Resource.Content.Text("foo", Uri.of(""))))
            }
        )

        withMcpServer(resources = resources) {
            assertThat(resources().list().coerce<List<McpResource>>().size, equalTo(1))
            assertThat(resources().listTemplates().coerce<List<McpResource>>().size, equalTo(1))
            assertThat(
                resources().read(ResourceRequest(Uri.of("https://http4k.org"))).coerce<ResourceResponse.Ok>(),
                equalTo(ResourceResponse.Ok(listOf(Resource.Content.Text("foo", Uri.of("")))))
            )
        }
    }

    @Test
    fun `can complete references`() {
        val completions = completions(
            Reference.ResourceTemplate(Uri.of("https://http4k.org")) bind {
                CompletionResponse.Ok(listOf("1", "2"))
            }
        )

        withMcpServer(completions = completions) {
            assertThat(
                completions()
                    .complete(
                        Reference.ResourceTemplate(Uri.of("https://http4k.org")),
                        CompletionRequest(CompletionArgument("foo", "bar"))
                    ).coerce<CompletionResponse.Ok>(),
                equalTo(CompletionResponse.Ok(listOf("1", "2")))
            )
        }

        sessionEventTracking
    }

    @Test
    fun `can list and call tools`() {
        val toolArg = Tool.Arg.string().required("name")
        val output = Tool.Output.auto(FooBar("bar")).toLens()

        val tools = tools(
            Tool("reverse", "description", toolArg) bind {
                ToolResponse.Ok(listOf(Content.Text(toolArg(it).reversed())))
            },
            Tool("reverseStructured", "description", toolArg) bind {
                ToolResponse.Ok().with(output of FooBar(toolArg(it).reversed()))
            },
        )

        withMcpServer(tools = tools) {
            assertThat(tools().list().coerce<List<McpTool>>().size, equalTo(2))
            assertThat(
                tools().call(ToolName.of("reverse"), ToolRequest().with(toolArg of "foobar")).coerce<ToolResponse.Ok>(),
                equalTo(ToolResponse.Ok(listOf(Content.Text("raboof"))))
            )
            assertThat(
                tools().call(ToolName.of("reverseStructured"), ToolRequest().with(toolArg of "foobar"))
                    .coerce<ToolResponse.Ok>(),
                equalTo(ToolResponse.Ok(listOf(Content.Text("""{"foo":"raboof"}""")), obj("foo" to string("raboof"))))
            )
        }
    }

    @Test
    fun `can receive tool change notifications`() {
        if (!doesNotifications) return

        val toolArg = Tool.Arg.string().required("name")
        val tools = tools(
            Tool("reverse", "description", toolArg) bind {
                ToolResponse.Ok(listOf(Content.Text(toolArg(it).reversed())))
            }
        )

        withMcpServer(tools = tools) {
            val latch = CountDownLatch(1)

            tools().onChange { latch.countDown() }

            assertThat(tools().list().coerce<List<McpTool>>().size, equalTo(1))

            tools.items = emptyList()

            require(latch.await(2, SECONDS))

            assertThat(tools().list().coerce<List<McpTool>>().size, equalTo(0))
        }
    }

    @Test
    fun `task lifecycle - create, list, get, store result, cancel`() {
        val taskId = TaskId.of("lifecycle-task")
        val now = Instant.now()
        val workingTask = Task(taskId, TaskStatus.working, "Processing...", now, now)
        val completedTask = Task(taskId, TaskStatus.completed, "Done", now, now)
        val expectedResult = mapOf("answer" to "42", "status" to "success")

        val tools = tools(
            Tool("start-task", "starts a task") bind {
                it.client.updateTask(workingTask)
                ToolResponse.Ok(Content.Text("started"))
            },
            Tool("complete-task", "completes a task") bind {
                it.client.updateTask(completedTask)
                it.client.storeTaskResult(taskId, expectedResult)
                ToolResponse.Ok(Content.Text("completed"))
            }
        )

        withMcpServer(tools = tools) {
            tools().call(ToolName.of("start-task"), ToolRequest(meta = Meta(MetaKey.progressToken<Any>().toLens() of "tasks")))

            val tasks = tasks().list().valueOrNull()
            assertThat(tasks?.any { it.taskId == taskId }, equalTo(true))

            val retrieved = tasks().get(taskId).valueOrNull()
            assertThat(retrieved?.taskId, equalTo(taskId))
            assertThat(retrieved?.status, equalTo(TaskStatus.working))

            tools().call(ToolName.of("complete-task"), ToolRequest(meta = Meta(MetaKey.progressToken<Any>().toLens() of "tasks")))

            val result = tasks().result(taskId).valueOrNull()
            assertThat(result, equalTo(expectedResult))

            val cancelResult = tasks().cancel(taskId)
            assertThat(cancelResult.valueOrNull(), equalTo(Unit))

            assertThat(tasks().get(taskId).valueOrNull(), absent())
        }
    }

    @Test
    fun `tool can return error response`() {
        val toolArg = Tool.Arg.string().required("name")
        val tools = tools(
            Tool("failing", "description", toolArg) bind { ToolResponse.Error("oh no") }
        )

        withMcpServer(tools = tools) {
            val call = tools().call(ToolName.of("failing"), ToolRequest().with(toolArg of "boom"))
            val actual = call.valueOrNull()

            assertThat(actual, present(isA<ToolResponse.Error>()))
        }
    }

    @Test
    fun `tool can return ElicitationRequired response`() {
        val elicitationId = ElicitationId.of("test-elicitation-123")
        val elicitationUrl = Uri.of("https://example.com/auth")

        val elicitationRequired = ToolResponse.ElicitationRequired(
            elicitations = listOf(
                McpElicitations.Request.Params.Url(
                    message = "Please authorize access",
                    url = elicitationUrl,
                    elicitationId = elicitationId
                )
            ),
            message = "Authorization required"
        )

        val tools = tools(
            Tool("needs-auth", "tool that requires authorization") bind {
                elicitationRequired
            }
        )

        withMcpServer(tools = tools) {
            val result = tools().call(ToolName.of("needs-auth"), ToolRequest()).orThrow { Exception(it.toString()) }
            assertThat(result, equalTo(elicitationRequired))
        }
    }

    abstract fun toPolyHandler(protocol: McpProtocol<T>): PolyHandler

    abstract fun clientFor(port: Int): McpClient
}
