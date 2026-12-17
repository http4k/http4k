/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.a2a.protocol.messages

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.ai.a2a.model.ContextId
import org.http4k.ai.a2a.model.PageToken
import org.http4k.ai.a2a.model.TaskId
import org.http4k.ai.a2a.model.TaskState
import org.http4k.ai.a2a.protocol.A2ARpcMethod
import org.http4k.ai.a2a.util.A2AJson
import org.http4k.core.ContentType.Companion.APPLICATION_JSON
import org.http4k.testing.Approver
import org.http4k.testing.JsonApprovalTest
import org.http4k.testing.assertApproved
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(JsonApprovalTest::class)
class A2ATaskTest {

    @Test
    fun `Get Request roundtrips correctly`(approver: Approver) {
        val request = A2ATask.Get.Request(
            params = A2ATask.Get.Request.Params(
                id = TaskId.of("task-123"),
                historyLength = 10
            ),
            id = "1"
        )
        val json = A2AJson.asFormatString(request)
        approver.assertApproved(json, APPLICATION_JSON)
        assertThat(A2AJson.asA<A2ATask.Get.Request>(json), equalTo(request))
    }

    @Test
    fun `Cancel Request roundtrips correctly`(approver: Approver) {
        val request = A2ATask.Cancel.Request(
            params = A2ATask.Cancel.Request.Params(id = TaskId.of("task-456")),
            id = "1"
        )
        val json = A2AJson.asFormatString(request)
        approver.assertApproved(json, APPLICATION_JSON)
        assertThat(A2AJson.asA<A2ATask.Cancel.Request>(json), equalTo(request))
    }

    @Test
    fun `Resubscribe Request roundtrips correctly`(approver: Approver) {
        val request = A2ATask.Resubscribe.Request(
            params = A2ATask.Resubscribe.Request.Params(id = TaskId.of("task-789")),
            id = "1"
        )
        val json = A2AJson.asFormatString(request)
        approver.assertApproved(json, APPLICATION_JSON)
        assertThat(A2AJson.asA<A2ATask.Resubscribe.Request>(json), equalTo(request))
    }

    @Test
    fun `Get method is tasks_get`() {
        assertThat(
            A2ATask.Get.Request(
                params = A2ATask.Get.Request.Params(id = TaskId.of("any")),
                id = "1"
            ).method, equalTo(A2ARpcMethod.of("GetTask"))
        )
    }

    @Test
    fun `Cancel method is tasks_cancel`() {
        assertThat(
            A2ATask.Cancel.Request(
                params = A2ATask.Cancel.Request.Params(id = TaskId.of("any")),
                id = "1"
            ).method, equalTo(A2ARpcMethod.of("CancelTask"))
        )
    }

    @Test
    fun `Resubscribe method is tasks_resubscribe`() {
        assertThat(
            A2ATask.Resubscribe.Request(
                params = A2ATask.Resubscribe.Request.Params(id = TaskId.of("any")),
                id = "1"
            ).method, equalTo(A2ARpcMethod.of("SubscribeToTask"))
        )
    }

    @Test
    fun `List method is tasks_list`() {
        assertThat(
            A2ATask.ListTasks.Request(
                params = A2ATask.ListTasks.Request.Params(),
                id = "1"
            ).method, equalTo(A2ARpcMethod.of("ListTasks"))
        )
    }

    @Test
    fun `List Request roundtrips correctly`(approver: Approver) {
        val request = A2ATask.ListTasks.Request(
            params = A2ATask.ListTasks.Request.Params(
                contextId = ContextId.of("ctx-123"),
                status = TaskState.TASK_STATE_WORKING,
                pageSize = 25,
                pageToken = PageToken.of("token-abc")
            ),
            id = "1"
        )
        val json = A2AJson.asFormatString(request)
        approver.assertApproved(json, APPLICATION_JSON)
        assertThat(A2AJson.asA<A2ATask.ListTasks.Request>(json), equalTo(request))
    }

    @Test
    fun `List Response roundtrips correctly`(approver: Approver) {
        val response = A2ATask.ListTasks.Response(
            result = A2ATask.ListTasks.Response.Result(
                tasks = emptyList(),
                totalSize = 100,
                nextPageToken = PageToken.of("next-token"),
                pageSize = 50
            ),
            id = "1"
        )
        val json = A2AJson.asFormatString(response)
        approver.assertApproved(json, APPLICATION_JSON)
        assertThat(A2AJson.asA<A2ATask.ListTasks.Response>(json), equalTo(response))
    }
}
