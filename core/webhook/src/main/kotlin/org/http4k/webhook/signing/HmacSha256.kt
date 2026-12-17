package org.http4k.webhook.signing

import org.http4k.core.Body
import org.http4k.security.Sha256.hmac
import org.http4k.security.secureEquals
import org.http4k.webhook.WebhookId
import org.http4k.webhook.WebhookTimestamp
import org.http4k.webhook.signing.SignatureIdentifier.v1
import java.nio.ByteBuffer

/**
 * HMAC 256 symmetric implementation of Webhook signing scheme
 */
object HmacSha256 {

    private const val DELIMITER = '.'

    fun Signer(signingSecret: HmacSha256SigningSecret) = WebhookSigner { id, timestamp, body ->
        require(DELIMITER !in id.value) {
            "WebhookId must not contain the signing delimiter '$DELIMITER'"
        }
        calculateSignature(id, timestamp, body, signingSecret)
    }

    fun Verifier(signingSecret: HmacSha256SigningSecret) = WebhookSignatureVerifier { id, timestamp, signature, body ->
        if (DELIMITER in id.value) {
            false
        } else {
            secureEquals(signature.value, calculateSignature(id, timestamp, body, signingSecret).value)
        }
    }

    private fun calculateSignature(
        id: WebhookId,
        timestamp: WebhookTimestamp,
        body: Body,
        secret: HmacSha256SigningSecret
    ): WebhookSignature {
        val contentToSign = "$id$DELIMITER${timestamp.asInstant()}$DELIMITER".toByteArray() + body.payload.bytes()
        return WebhookSignature.of(
            v1,
            SignedPayload.encode(hmac(secret.withNoPrefix().toByteArray(), contentToSign))
        )
    }

    private fun ByteBuffer.bytes() = ByteArray(remaining()).also { duplicate().get(it) }
}
