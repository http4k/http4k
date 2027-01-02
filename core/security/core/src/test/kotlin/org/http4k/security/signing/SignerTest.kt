package org.http4k.security.signing

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import com.natpryce.hamkrest.throws
import org.http4k.security.signing.SigningAlgorithm.ECDSA_P256_SHA256
import org.http4k.security.signing.SigningAlgorithm.ECDSA_P384_SHA384
import org.http4k.security.signing.SigningAlgorithm.ED25519
import org.http4k.security.signing.SigningAlgorithm.HMAC_SHA256
import org.http4k.security.signing.SigningAlgorithm.RSA_PKCS1_SHA256
import org.http4k.security.signing.SigningAlgorithm.RSA_PSS_SHA256
import org.http4k.security.signing.SigningAlgorithm.RSA_PSS_SHA512
import org.junit.jupiter.api.Test
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.PublicKey
import java.security.Signature
import java.security.interfaces.ECPrivateKey
import java.security.interfaces.EdECPrivateKey
import java.security.interfaces.RSAPrivateKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.MGF1ParameterSpec
import java.security.spec.PSSParameterSpec

class SignerTest {

    private val input = "the bytes to sign".toByteArray()

    @Test
    fun `signs with RSA PKCS#1 v1_5 and SHA-256`() {
        val keys = rsaKeys()

        val signer = Signer.RsaPkcs1Sha256(keys.private as RSAPrivateKey)

        assertThat(signer.algorithm, equalTo(RSA_PKCS1_SHA256))
        assertThat(verifies(Signature.getInstance("SHA256withRSA"), keys.public, signer(input)), equalTo(true))
    }

    @Test
    fun `signs with RSA-PSS and SHA-256`() {
        val keys = rsaKeys()

        val signer = Signer.RsaPssSha256(keys.private as RSAPrivateKey)

        val verifier = Signature.getInstance("RSASSA-PSS")
            .apply { setParameter(PSSParameterSpec("SHA-256", "MGF1", MGF1ParameterSpec.SHA256, 32, 1)) }
        assertThat(signer.algorithm, equalTo(RSA_PSS_SHA256))
        assertThat(verifies(verifier, keys.public, signer(input)), equalTo(true))
    }

    @Test
    fun `signs with RSA-PSS and SHA-512`() {
        val keys = rsaKeys()

        val signer = Signer.RsaPssSha512(keys.private as RSAPrivateKey)

        val verifier = Signature.getInstance("RSASSA-PSS")
            .apply { setParameter(PSSParameterSpec("SHA-512", "MGF1", MGF1ParameterSpec.SHA512, 64, 1)) }
        assertThat(signer.algorithm, equalTo(RSA_PSS_SHA512))
        assertThat(verifies(verifier, keys.public, signer(input)), equalTo(true))
    }

    @Test
    fun `signs with ECDSA P-256 as the raw r and s`() {
        val keys = ecKeys("secp256r1")

        val signature = Signer.EcdsaP256Sha256(keys.private as ECPrivateKey)(input)

        assertThat(signature.size, equalTo(64))
        assertThat(verifies(Signature.getInstance("SHA256withECDSAinP1363Format"), keys.public, signature), equalTo(true))
    }

    @Test
    fun `signs with ECDSA P-384 as the raw r and s`() {
        val keys = ecKeys("secp384r1")

        val signature = Signer.EcdsaP384Sha384(keys.private as ECPrivateKey)(input)

        assertThat(signature.size, equalTo(96))
        assertThat(verifies(Signature.getInstance("SHA384withECDSAinP1363Format"), keys.public, signature), equalTo(true))
    }

    @Test
    fun `rejects an EC key on another curve`() {
        val p384 = ecKeys("secp384r1").private as ECPrivateKey

        assertThat({ Signer.EcdsaP256Sha256(p384) }, throws<IllegalArgumentException>())
    }

    @Test
    fun `signs with Ed25519`() {
        val keys = KeyPairGenerator.getInstance("Ed25519").generateKeyPair()

        val signer = Signer.Ed25519(keys.private as EdECPrivateKey)

        assertThat(signer.algorithm, equalTo(ED25519))
        assertThat(verifies(Signature.getInstance("Ed25519"), keys.public, signer(input)), equalTo(true))
    }

    @Test
    fun `signs with HMAC-SHA256`() {
        val signer = Signer.HmacSha256("Jefe".toByteArray())

        val signature = signer("what do ya want for nothing?".toByteArray())

        assertThat(signer.algorithm, equalTo(HMAC_SHA256))
        assertThat(signature.toHex(), equalTo("5bdcc146bf60754e6a042426089575c75a003f089d2739839dec58b964ec3843"))
    }

    @Test
    fun `a signer can sign with a function, such as a call to a KMS`() {
        val signer = Signer(ECDSA_P256_SHA256) { it.reversedArray() }

        assertThat(signer.algorithm, equalTo(ECDSA_P256_SHA256))
        assertThat(signer(byteArrayOf(1, 2, 3)).toList(), equalTo(listOf<Byte>(3, 2, 1)))
    }

    @Test
    fun `each algorithm has its JWS name, and its RFC 9421 name when it has one`() {
        assertThat(
            SigningAlgorithm.entries.associateWith { it.jwsName to it.httpSignatureName },
            equalTo(
                mapOf(
                    RSA_PKCS1_SHA256 to ("RS256" to "rsa-v1_5-sha256"),
                    RSA_PSS_SHA256 to ("PS256" to null),
                    RSA_PSS_SHA512 to ("PS512" to "rsa-pss-sha512"),
                    ECDSA_P256_SHA256 to ("ES256" to "ecdsa-p256-sha256"),
                    ECDSA_P384_SHA384 to ("ES384" to "ecdsa-p384-sha384"),
                    ED25519 to ("EdDSA" to "ed25519"),
                    HMAC_SHA256 to ("HS256" to "hmac-sha256"),
                )
            )
        )
    }

    private fun rsaKeys(): KeyPair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()

    private fun ecKeys(curve: String): KeyPair =
        KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec(curve)) }.generateKeyPair()

    private fun verifies(verifier: Signature, key: PublicKey, signature: ByteArray) =
        verifier.run {
            initVerify(key)
            update(input)
            verify(signature)
        }

    private fun ByteArray.toHex() = joinToString("") { "%02x".format(it) }
}
