/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.protocol.messages

import org.http4k.ai.mcp.stateless.model.Content.Text
import org.http4k.ai.mcp.stateless.model.ElicitationAction.accept
import org.http4k.ai.mcp.stateless.model.ResultType
import org.http4k.ai.mcp.stateless.model.TaskId
import org.http4k.ai.mcp.stateless.model.TaskStatus.completed
import org.http4k.ai.mcp.stateless.model.TaskStatus.failed
import org.http4k.ai.mcp.stateless.model.TaskStatus.working
import org.http4k.ai.mcp.stateless.model.TaskSupport
import org.http4k.ai.mcp.stateless.model.ToolExecution
import org.http4k.ai.mcp.stateless.model.TtlMs
import org.http4k.ai.mcp.stateless.util.McpJson
import org.http4k.ai.model.ToolName
import org.http4k.core.ContentType.Companion.APPLICATION_JSON
import org.http4k.jsonrpc.ErrorMessage.Companion.InternalError
import org.http4k.testing.Approver
import org.http4k.testing.JsonApprovalTest
import org.http4k.testing.assertApproved
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import java.time.Instant

@ExtendWith(JsonApprovalTest::class)
class McpTaskTest {

    private val taskId = TaskId.of("786512e2-9e0d-44bd-8f29-789f320fe840")
    private val created = Instant.parse("2025-11-25T10:30:00Z")
    private val settled = Instant.parse("2025-11-25T10:50:00Z")

    @Test
    fun `a tasks-get request`(approver: Approver) =
        approver.roundTrips(McpTask.Get.Request(McpTask.Get.Request.Params(taskId), 8L))

    @Test
    fun `a tasks-update request carrying responses to outstanding input requests`(approver: Approver) =
        approver.roundTrips(
            McpTask.Update.Request(
                McpTask.Update.Request.Params(
                    taskId, mapOf("name" to McpElicitation.Result(accept, McpJson.obj("input" to McpJson.string("Luca"))))
                ), 6L
            )
        )

    @Test
    fun `a tasks-update request drops an input response which is not an elicitation result`(approver: Approver) =
        approver.approvesParsed<McpTask.Update.Request>(
            """{"jsonrpc":"2.0","id":1,"method":"tasks/update","params":{"taskId":"task-123",""" +
                """"inputResponses":{"unknown-key":{"ignored":true},"confirm":{"action":"accept"}}}}"""
        )

    @Test
    fun `a tasks-cancel request`(approver: Approver) =
        approver.roundTrips(McpTask.Cancel.Request(McpTask.Cancel.Request.Params(taskId), 9L))

    @Test
    fun `a tool call answering with a task handle instead of a result`(approver: Approver) =
        approver.roundTrips(
            McpTool.Call.Response(
                McpTool.Call.Response.Result(
                    resultType = ResultType.task,
                    taskId = taskId,
                    status = working,
                    statusMessage = "The operation is now in progress.",
                    createdAt = created,
                    lastUpdatedAt = Instant.parse("2025-11-25T10:40:00Z"),
                    ttlMs = TtlMs.of(60000),
                    pollIntervalMs = 5000
                ), 1L
            )
        )

    @Test
    fun `a completed task carrying the original result`(approver: Approver) =
        approver.roundTrips(
            McpTask.Get.Response(
                McpTask.Result(
                    taskId = taskId,
                    status = completed,
                    createdAt = created,
                    lastUpdatedAt = settled,
                    ttlMs = TtlMs.of(3600000),
                    pollIntervalMs = 5000,
                    result = McpJson.asJsonObject(McpTool.Call.Response.Result(listOf(Text("Hello, Luca!")), isError = false))
                ), 8L
            )
        )

    @Test
    fun `a failed task carrying the protocol error`(approver: Approver) =
        approver.roundTrips(
            McpTask.Get.Response(
                McpTask.Result(
                    taskId = taskId,
                    status = failed,
                    createdAt = created,
                    lastUpdatedAt = settled,
                    error = InternalError(McpJson)
                ), 8L
            )
        )

    @Test
    fun `an ordinary tool result carries no task handle`(approver: Approver) =
        approver.roundTrips(McpTool.Call.Response.Result(isError = false))

    @Test
    fun `a listed tool says how it supports tasks`(approver: Approver) =
        approver.roundTrips(
            McpTool.List.Response(
                McpTool.List.Response.Result(
                    listOf(
                        McpTool(
                            ToolName.of("failing_job"), "Fails with a tool execution error", null,
                            mapOf("type" to "object"), null, null,
                            execution = ToolExecution(TaskSupport.required)
                        )
                    )
                ), 1L
            )
        )

    @Test
    fun `a tasks-cancel ack carries no task`(approver: Approver) =
        approver.roundTrips(McpTask.Cancel.Response(McpTask.Ack(), 1L))

    @Test
    fun `a tasks-update ack carries no task`(approver: Approver) =
        approver.roundTrips(McpTask.Update.Response(McpTask.Ack(), 1L))
}

// for input whose parsing is the point: the JSON is what the test is about
private inline fun <reified T : Any> Approver.approvesParsed(json: String) =
    assertApproved(McpJson.asFormatString(McpJson.asA<T>(json)), APPLICATION_JSON)
