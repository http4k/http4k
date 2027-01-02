/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.mpp

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import dev.forkhandles.result4k.Failure
import dev.forkhandles.result4k.Success
import org.http4k.ai.mcp.stateless.ToolRequest
import org.http4k.ai.mcp.stateless.ToolResponse.Error
import org.http4k.ai.mcp.stateless.ToolResponse.Ok
import org.http4k.ai.mcp.stateless.model.Content.Text
import org.http4k.ai.mcp.stateless.model.Meta
import org.http4k.ai.mcp.stateless.mpp.MppPaymentCheck.Free
import org.http4k.ai.mcp.stateless.mpp.MppPaymentCheck.Required
import org.http4k.ai.mcp.stateless.then
import org.http4k.connect.RemoteFailure
import org.http4k.connect.mpp.MppMoshi
import org.http4k.connect.mpp.MppVerifier
import org.http4k.connect.mpp.model.Challenge
import org.http4k.connect.mpp.model.ChallengeId
import org.http4k.connect.mpp.model.ChargeRequest
import org.http4k.connect.mpp.model.Credential
import org.http4k.connect.mpp.model.Currency
import org.http4k.connect.mpp.model.PaymentAmount
import org.http4k.connect.mpp.model.PaymentIntent
import org.http4k.connect.mpp.model.PaymentMethod
import org.http4k.connect.mpp.model.Realm
import org.http4k.connect.mpp.model.Receipt
import org.http4k.connect.mpp.model.ReceiptStatus
import org.http4k.core.Method.POST
import org.http4k.core.Status.Companion.BAD_REQUEST
import org.http4k.core.Uri
import org.http4k.lens.stateless.MetaKey
import org.junit.jupiter.api.Test
import java.time.Instant

class MppToolFilterTest {

    private val credentialLens = MetaKey.mppCredential().toLens()
    private val receiptLens = MetaKey.mppReceipt().toLens()

    private val challenge = Challenge(
        id = ChallengeId.of("challenge-123"),
        realm = Realm.of("api.example.com"),
        method = PaymentMethod.of("tempo"),
        intent = PaymentIntent.of("charge"),
        request = ChargeRequest(amount = PaymentAmount.of("1000"), currency = Currency.of("USD"))
    )

    private val credential = Credential(
        challenge = challenge,
        payload = mapOf("proof" to "0xsigned")
    )

    private val verifier = MppVerifier { _, cred ->
        Success(
            Receipt(
                status = ReceiptStatus.success,
                method = cred.challenge.method,
                timestamp = Instant.parse("2025-01-15T12:05:00Z"),
                challengeId = cred.challenge.id
            )
        )
    }

    private val handler = MppToolFilter(verifier) { Required(listOf(challenge)) }
        .then { Ok("success") }

    @Test
    fun `request without credential in meta returns error with challenges`() {
        val result = handler(ToolRequest()) as Error

        assertThat(result.content, equalTo(listOf(Text("Payment required"))))
        val json = MppMoshi.asFormatString(result.structuredContent!!)
        assertThat(json.contains("\"challenge-123\""), equalTo(true))
        assertThat(json.contains("\"amount\""), equalTo(true))
    }

    @Test
    fun `request with valid credential succeeds and includes receipt in meta`() {
        val result = handler(ToolRequest(meta = Meta(credentialLens of credential))) as Ok

        assertThat(result.content, equalTo(listOf(Text("success"))))
        val receipt = receiptLens(result.meta)!!
        assertThat(receipt.status, equalTo(ReceiptStatus.success))
        assertThat(receipt.method, equalTo(PaymentMethod.of("tempo")))
    }

    @Test
    fun `credential for a different payment is rejected without calling verifier`() {
        var verifierCalled = false
        val cheaperCredential = credential.copy(
            challenge = challenge.copy(request = ChargeRequest(amount = PaymentAmount.of("1"), currency = Currency.of("USD")))
        )
        val handler = MppToolFilter(MppVerifier { _, _ -> verifierCalled = true; verifier.verify(challenge, cheaperCredential) }) { Required(listOf(challenge)) }
            .then { Ok("success") }

        val result = handler(ToolRequest(meta = Meta(credentialLens of cheaperCredential))) as Error

        assertThat(result.content, equalTo(listOf(Text("Payment not valid for challenge"))))
        assertThat(verifierCalled, equalTo(false))
    }

    @Test
    fun `verification failure returns error with challenges`() {
        val failingVerifier = MppVerifier { _, _ -> Failure(RemoteFailure(POST, Uri.of("https://verify.example.com"), BAD_REQUEST, "bad signature")) }
        val failHandler = MppToolFilter(failingVerifier) { Required(listOf(challenge)) }
            .then { Ok("success") }

        val result = failHandler(ToolRequest(meta = Meta(credentialLens of credential))) as Error

        assertThat(result.content, equalTo(listOf(Text("bad signature"))))
        val json = MppMoshi.asFormatString(result.structuredContent!!)
        assertThat(json.contains("\"challenges\""), equalTo(true))
    }

    @Test
    fun `request passes through without payment when check returns Free`() {
        val freeHandler = MppToolFilter(verifier) { Free }
            .then { Ok("free content") }

        val result = freeHandler(ToolRequest()) as Ok

        assertThat(result.content, equalTo(listOf(Text("free content"))))
    }
}
