package org.http4k.security

import com.natpryce.hamkrest.absent
import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.core.ContentType.Companion.APPLICATION_JSON
import org.http4k.core.Method.POST
import org.http4k.core.Request
import org.http4k.core.Uri
import org.http4k.core.body.form
import org.http4k.security.signing.Signer
import org.http4k.security.signing.SigningAlgorithm.ECDSA_P256_SHA256
import org.http4k.testing.Approver
import org.http4k.testing.JsonApprovalTest
import org.http4k.testing.assertApproved
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.interfaces.ECPrivateKey
import java.security.spec.ECGenParameterSpec
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset.UTC
import java.util.Base64

@ExtendWith(JsonApprovalTest::class)
class PrivateKeyJwtTest {

    private val clock = Clock.fixed(Instant.parse("2027-01-02T10:00:00Z"), UTC)
    private val audience = Uri.of("https://auth.example")
    private val tokenRequest = Request(POST, "/token").body("grant_type=client_credentials")
    private val signed = mutableListOf<String>()
    private val fakeSigner = Signer(ECDSA_P256_SHA256) { signed += String(it); "signature".toByteArray() }

    @Test
    fun `puts a JWT assertion in the form, with no client id`() {
        val authenticated = PrivateKeyJwt("my-client", fakeSigner, audience, clock = clock).authenticate(tokenRequest)

        assertThat(authenticated.form("client_assertion_type"), equalTo("urn:ietf:params:oauth:client-assertion-type:jwt-bearer"))
        assertThat(authenticated.form("client_assertion")?.split(".")?.size, equalTo(3))
        assertThat(authenticated.form("client_id"), absent())
    }

    @Test
    fun `names the client, has the audience as its only audience, and expires in a minute`(approver: Approver) {
        approver.assertApproved(
            PrivateKeyJwt("my-client", fakeSigner, audience, clock = clock, jwtId = { "jwt-1" }).decodedAssertion(),
            APPLICATION_JSON
        )
    }

    @Test
    fun `every option shows in the JWT`(approver: Approver) {
        val options = PrivateKeyJwt.Options(
            lifetime = Duration.ofMinutes(5),
            keyId = "key-1",
            x5tS256 = "thumbprint",
            type = "JWT",
        )

        approver.assertApproved(
            PrivateKeyJwt("my-client", fakeSigner, audience, options, clock, jwtId = { "jwt-1" }).decodedAssertion(),
            APPLICATION_JSON
        )
    }

    @Test
    fun `can send the client id too`() {
        val authenticated = PrivateKeyJwt(
            "my-client", fakeSigner, audience, PrivateKeyJwt.Options(sendClientId = true), clock
        ).authenticate(tokenRequest)

        assertThat(authenticated.form("client_id"), equalTo("my-client"))
    }

    @Test
    fun `signs the encoded header and claims`() {
        val (header, claims, signature) = PrivateKeyJwt("my-client", fakeSigner, audience, clock = clock).assertion()

        assertThat(signed, equalTo(listOf("$header.$claims")))
        assertThat(signature.decoded(), equalTo("signature"))
    }

    @Test
    fun `each request gets a fresh JWT`() {
        val authentication = PrivateKeyJwt("my-client", fakeSigner, audience, clock = clock)

        assertThat(authentication.assertion() == authentication.assertion(), equalTo(false))
    }

    @Test
    fun `a JWT signed with a real key verifies`() {
        val keys = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()

        val (header, claims, signature) =
            PrivateKeyJwt("my-client", Signer.EcdsaP256Sha256(keys.private as ECPrivateKey), audience).assertion()

        val verified = Signature.getInstance("SHA256withECDSAinP1363Format").run {
            initVerify(keys.public)
            update("$header.$claims".toByteArray())
            verify(Base64.getUrlDecoder().decode(signature))
        }
        assertThat(verified, equalTo(true))
    }

    private fun PrivateKeyJwt.assertion() = authenticate(tokenRequest).form("client_assertion")!!.split(".")

    private fun PrivateKeyJwt.decodedAssertion(): String {
        val (header, claims) = assertion()
        return """{"header": ${header.decoded()}, "claims": ${claims.decoded()}}"""
    }

    private fun String.decoded() = String(Base64.getUrlDecoder().decode(this))
}
