package org.http4k.connect.amazon.kms

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.bouncycastle.jce.provider.BouncyCastleProvider
import org.http4k.connect.amazon.kms.KMSKeySpec.Companion.KMS_KEY_SPECS
import org.http4k.connect.amazon.kms.KMSSigningAlgorithm.Companion.KMS_ALGORITHMS
import org.http4k.connect.amazon.kms.model.MessageType.Companion.DIGEST
import org.http4k.connect.amazon.kms.model.SigningAlgorithm
import org.http4k.connect.model.Base64Blob
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import java.security.MessageDigest
import java.security.SecureRandom

class KMSSigningAlgorithmTest {

    @ParameterizedTest
    @MethodSource("algorithms")
    fun `can sign and verify`(algorithm: Pair<SigningAlgorithm, KMSSigningAlgorithm>) {
        val keypair = algorithm.first.genKeyPair()

        val message = Base64Blob.encode("foobar")
        val signature = algorithm.second.sign(keypair.private, message)

        assertThat(algorithm.second.verify(keypair.public, message, signature), equalTo(true))

        val invalid = Base64Blob.encode(signature.decodedBytes().reversed().toByteArray())
        assertThat(algorithm.second.verify(keypair.public, message, invalid), equalTo(false))
    }

    @ParameterizedTest
    @MethodSource("digestAlgorithms")
    fun `can sign a digest that verifies over the message`(algorithm: Pair<SigningAlgorithm, KMSSigningAlgorithm>) {
        val keypair = algorithm.first.genKeyPair()
        val signer = algorithm.second

        val message = Base64Blob.encode("foobar")
        val digest = Base64Blob.encode(
            MessageDigest.getInstance(requireNotNull(signer.digestAlgorithm)).digest(message.decodedBytes())
        )
        val signature = signer.sign(keypair.private, digest, DIGEST)

        assertThat(signer.verify(keypair.public, message, signature), equalTo(true))
        assertThat(signer.verify(keypair.public, digest, signature, DIGEST), equalTo(true))
    }

    companion object {
        @JvmStatic
        fun algorithms() = KMS_ALGORITHMS.toList()

        @JvmStatic
        fun digestAlgorithms() = KMS_ALGORITHMS.toList().filter { it.second.digestAlgorithm != null }
    }
}

private fun SigningAlgorithm.genKeyPair() = KMS_KEY_SPECS.values
    .first { this in it.signingAlgorithms }
    .keyPair(BouncyCastleProvider(), SecureRandom())
    ?: error("no key pair for $this")
