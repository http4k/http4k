package org.http4k.connect.amazon.kms

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.endsWith
import com.natpryce.hamkrest.equalTo
import com.natpryce.hamkrest.present
import dev.forkhandles.result4k.failureOrNull
import org.bouncycastle.asn1.x509.SubjectPublicKeyInfo
import org.bouncycastle.crypto.digests.SHAKEDigest
import org.bouncycastle.jce.provider.BouncyCastleProvider
import org.http4k.connect.amazon.AwsContract
import org.http4k.connect.amazon.core.model.KMSKeyId
import org.http4k.connect.amazon.core.model.toARN
import org.http4k.connect.amazon.kms.model.EncapsulationAlgorithm.Companion.ML_KEM
import org.http4k.connect.amazon.kms.model.EncryptionAlgorithm.Companion.RSAES_OAEP_SHA_256
import org.http4k.connect.amazon.kms.model.KeySpec
import org.http4k.connect.amazon.kms.model.KeySpec.Companion.ECC_NIST_P256
import org.http4k.connect.amazon.kms.model.KeySpec.Companion.ECC_NIST_P521
import org.http4k.connect.amazon.kms.model.KeySpec.Companion.ECC_SECG_P256K1
import org.http4k.connect.amazon.kms.model.KeySpec.Companion.ML_DSA_65
import org.http4k.connect.amazon.kms.model.KeySpec.Companion.ML_KEM_768
import org.http4k.connect.amazon.kms.model.KeySpec.Companion.RSA_2048
import org.http4k.connect.amazon.kms.model.KeySpec.Companion.RSA_3072
import org.http4k.connect.amazon.kms.model.KeyUsage.Companion.ENCAPSULATE_DECAPSULATE
import org.http4k.connect.amazon.kms.model.KeyUsage.Companion.ENCRYPT_DECRYPT
import org.http4k.connect.amazon.kms.model.KeyUsage.Companion.SIGN_VERIFY
import org.http4k.connect.amazon.kms.model.MessageType.Companion.DIGEST
import org.http4k.connect.amazon.kms.model.MessageType.Companion.EXTERNAL_MU
import org.http4k.connect.amazon.kms.model.MessageType.Companion.RAW
import org.http4k.connect.amazon.kms.model.SigningAlgorithm.Companion.ECDSA_SHA_256
import org.http4k.connect.amazon.kms.model.SigningAlgorithm.Companion.ECDSA_SHA_512
import org.http4k.connect.amazon.kms.model.SigningAlgorithm.Companion.ML_DSA_SHAKE_256
import org.http4k.connect.amazon.kms.model.SigningAlgorithm.Companion.RSASSA_PKCS1_V1_5_SHA_256
import org.http4k.connect.amazon.kms.model.SigningAlgorithm.Companion.RSASSA_PSS_SHA_256
import org.http4k.connect.model.Base64Blob
import org.http4k.connect.successValue
import org.http4k.core.Status.Companion.BAD_REQUEST
import org.junit.jupiter.api.Test
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import javax.crypto.KEM

interface KMSContract : AwsContract {
    private val kms get() = KMS.Http(aws.region, { aws.credentials }, http)

    @Test
    fun `encrypt-decrypt key lifecycle`() {
        val plaintextString = Base64Blob.encode("hello there")
        val plaintextBinary = Base64Blob.of("GiD3+7WHA+0nJYnGIB3E25tm5rJqwlYi2IpLzEDRqE0ymw==")

        val creation = kms.createKey(RSA_3072, ENCRYPT_DECRYPT).successValue()

        val keyId = creation.KeyMetadata.KeyId
        assertThat(keyId, present())

        assertThat(kms.listKeys().successValue().Keys.any { it.KeyId == keyId }, equalTo(true))

        try {
            val describe = kms.describeKey(keyId).successValue()
            assertThat(describe.KeyMetadata.KeyId, equalTo(keyId))

            val encryptText = kms.encrypt(keyId, plaintextString, RSAES_OAEP_SHA_256).successValue()
            assertThat(encryptText.KeyId.toARN().value, endsWith(keyId.value))

            val decryptText = kms.decrypt(keyId, encryptText.CiphertextBlob, RSAES_OAEP_SHA_256).successValue()
            assertThat(decryptText.KeyId.toARN().value, endsWith(keyId.value))
            assertThat(decryptText.Plaintext, equalTo(plaintextString))

            val encryptBinary = kms.encrypt(keyId, plaintextBinary, RSAES_OAEP_SHA_256).successValue()
            assertThat(encryptBinary.KeyId.toARN().value, endsWith(keyId.value))

            val decryptBinary = kms.decrypt(keyId, encryptBinary.CiphertextBlob, RSAES_OAEP_SHA_256).successValue()
            assertThat(decryptBinary.KeyId.toARN().value, endsWith(keyId.value))
            assertThat(decryptBinary.Plaintext, equalTo(plaintextBinary))

            val publicKey = kms.getPublicKey(keyId).successValue()
            assertThat(publicKey.KeyId.toARN().value, endsWith(keyId.value))
        } finally {
            val deletion = kms.scheduleKeyDeletion(keyId, 7).successValue()
            assertThat(deletion.KeyId.toARN().value, endsWith(keyId.value))
        }
    }

    @Test
    fun `RSA sign-verify key lifecycle`() {
        val message1 = Base64Blob.encode("hello there")
        val message2 = Base64Blob.encode("goodbye there")

        val creation = kms.createKey(RSA_3072, SIGN_VERIFY).successValue()
        val keyId = creation.KeyMetadata.KeyId
        assertThat(keyId, present())

        try {
            val describe = kms.describeKey(keyId).successValue()
            assertThat(describe.KeyMetadata.KeyId, equalTo(keyId))

            val signed = kms.sign(keyId, message1, RSASSA_PSS_SHA_256).successValue()
            assertThat(signed.SigningAlgorithm, equalTo(RSASSA_PSS_SHA_256))

            val verification = kms.verify(keyId, message1, signed.Signature, RSASSA_PSS_SHA_256).successValue()
            assertThat(verification.SignatureValid, equalTo(true))

            val verificationFailure =
                kms.verify(keyId, message2, signed.Signature, RSASSA_PSS_SHA_256).failureOrNull()
            assertThat(verificationFailure!!.status, equalTo(BAD_REQUEST))
        } finally {
            val deletion = kms.scheduleKeyDeletion(keyId, 7).successValue()
            assertThat(deletion.KeyId.toARN().value, endsWith(keyId.value))
        }
    }

    @Test
    fun `ECDSA sign-verify key lifecycle`() {
        val message1 = Base64Blob.encode("hello there")
        val message2 = Base64Blob.encode("General Kenobi!")

        val creation = kms.createKey(ECC_NIST_P521, SIGN_VERIFY).successValue()
        val keyId = creation.KeyMetadata.KeyId
        assertThat(keyId, present())

        try {
            val describe = kms.describeKey(keyId).successValue()
            assertThat(describe.KeyMetadata.KeyId, equalTo(keyId))

            val signed = kms.sign(keyId, message1, ECDSA_SHA_512).successValue()
            assertThat(signed.SigningAlgorithm, equalTo(ECDSA_SHA_512))

            val verification = kms.verify(keyId, message1, signed.Signature, ECDSA_SHA_512).successValue()
            assertThat(verification.SignatureValid, equalTo(true))

            val verificationFailure =
                kms.verify(keyId, message2, signed.Signature, ECDSA_SHA_512).failureOrNull()
            assertThat(verificationFailure!!.status, equalTo(BAD_REQUEST))
        } finally {
            val deletion = kms.scheduleKeyDeletion(keyId, 7).successValue()
            assertThat(deletion.KeyId.toARN().value, endsWith(keyId.value))
        }
    }

    @Test
    fun `retrieve RSA key for signing`() {
        val message1 = Base64Blob.encode("hello there")

        val creation = kms.createKey(RSA_2048, SIGN_VERIFY).successValue()
        val keyId = creation.KeyMetadata.KeyId
        assertThat(keyId, present())

        try {
            val signed = kms.sign(keyId, message1, RSASSA_PKCS1_V1_5_SHA_256).successValue()

            assertThat(signed.SigningAlgorithm, equalTo(RSASSA_PKCS1_V1_5_SHA_256))

            val publicKey = kms.getPublicKey(keyId).successValue().PublicKey

            val keySpec = X509EncodedKeySpec(publicKey.decodedBytes())

            assertThat(
                Signature.getInstance("SHA256withRSA").apply {
                    initVerify(KeyFactory.getInstance("RSA").generatePublic(keySpec))
                    update(message1.decodedBytes())
                }.verify(signed.Signature.decodedBytes()), equalTo(true)
            )
        } finally {
            val deletion = kms.scheduleKeyDeletion(keyId, 7).successValue()
            assertThat(deletion.KeyId.toARN().value, endsWith(keyId.value))
        }
    }

    @Test
    fun `retrieve ECDSA key for signing`() {
        val message1 = Base64Blob.encode("hello there")

        val creation = kms.createKey(ECC_NIST_P521, SIGN_VERIFY).successValue()
        val keyId = creation.KeyMetadata.KeyId
        assertThat(keyId, present())

        try {
            val signed = kms.sign(keyId, message1, ECDSA_SHA_512).successValue()

            assertThat(signed.SigningAlgorithm, equalTo(ECDSA_SHA_512))

            val publicKeyContent = kms.getPublicKey(keyId).successValue().PublicKey

            val keySpec = X509EncodedKeySpec(publicKeyContent.decodedBytes())
            val publicKey = KeyFactory.getInstance("ECDSA", BouncyCastleProvider()).generatePublic(keySpec)

            assertThat(
                Signature.getInstance("SHA512withECDSA", BouncyCastleProvider()).apply {
                    initVerify(publicKey)
                    update(message1.decodedBytes())
                }.verify(signed.Signature.decodedBytes()), equalTo(true)
            )
        } finally {
            val deletion = kms.scheduleKeyDeletion(keyId, 7).successValue()
            assertThat(deletion.KeyId.toARN().value, endsWith(keyId.value))
        }
    }

    @Test
    fun `verify with missing key`() {
        val keyId = kms.createKey(RSA_2048, SIGN_VERIFY).successValue().KeyMetadata.KeyId

        try {
            val message1 = Base64Blob.encode("General Kenobi!")
            val signed = kms.sign(keyId, message1, RSASSA_PKCS1_V1_5_SHA_256).successValue()

            val verificationFailure =
                kms.verify(KMSKeyId.of("missingKey"), message1, signed.Signature, RSASSA_PKCS1_V1_5_SHA_256)
                    .failureOrNull()
            assertThat(verificationFailure!!.status, equalTo(BAD_REQUEST))
        } finally {
            kms.scheduleKeyDeletion(keyId, 7).successValue()
        }
    }

    @Test
    fun `key cannot verify signature of another key`() {
        val key1 = kms.createKey(RSA_2048, SIGN_VERIFY).successValue().KeyMetadata.KeyId
        val key2 = kms.createKey(RSA_2048, SIGN_VERIFY).successValue().KeyMetadata.KeyId

        try {
            val message1 = Base64Blob.encode("General Kenobi!")

            val signed = kms.sign(key1, message1, RSASSA_PKCS1_V1_5_SHA_256).successValue()

            val verificationFailure =
                kms.verify(key2, message1, signed.Signature, RSASSA_PKCS1_V1_5_SHA_256).failureOrNull()
            assertThat(verificationFailure!!.status, equalTo(BAD_REQUEST))
        } finally {
            kms.scheduleKeyDeletion(key1, 7)
            kms.scheduleKeyDeletion(key2, 7).successValue()
        }
    }

    @Test
    fun `an elliptic curve key signs with the one algorithm for its curve`() {
        val keyId = kms.createKey(ECC_NIST_P256, SIGN_VERIFY).successValue().KeyMetadata.KeyId

        try {
            assertThat(kms.getPublicKey(keyId).successValue().SigningAlgorithms, equalTo(listOf(ECDSA_SHA_256)))
        } finally {
            kms.scheduleKeyDeletion(keyId, 7).successValue()
        }
    }

    @Test
    fun `retrieve secp256k1 key for signing`() {
        val message = Base64Blob.encode("hello there")

        val keyId = kms.createKey(ECC_SECG_P256K1, SIGN_VERIFY).successValue().KeyMetadata.KeyId

        try {
            val signed = kms.sign(keyId, message, ECDSA_SHA_256).successValue()
            val publicKey = kms.getPublicKey(keyId).successValue()

            assertThat(publicKey.SigningAlgorithms, equalTo(listOf(ECDSA_SHA_256)))
            assertThat(
                Signature.getInstance("SHA256withECDSA", BouncyCastleProvider()).run {
                    initVerify(
                        KeyFactory.getInstance("ECDSA", BouncyCastleProvider())
                            .generatePublic(X509EncodedKeySpec(publicKey.PublicKey.decodedBytes()))
                    )
                    update(message.decodedBytes())
                    verify(signed.Signature.decodedBytes())
                },
                equalTo(true)
            )
        } finally {
            kms.scheduleKeyDeletion(keyId, 7).successValue()
        }
    }

    @Test
    fun `cannot create a key with an unsupported key spec`() {
        val failure = kms.createKey(KeySpec.of("NOT_A_SPEC"), SIGN_VERIFY).failureOrNull()

        assertThat(failure!!.status, equalTo(BAD_REQUEST))
    }

    @Test
    fun `a key refuses a signing algorithm it cannot use`() {
        val keyId = kms.createKey(ECC_NIST_P256, SIGN_VERIFY).successValue().KeyMetadata.KeyId

        try {
            val failure = kms.sign(keyId, Base64Blob.encode("hello there"), ECDSA_SHA_512).failureOrNull()
            assertThat(failure!!.status, equalTo(BAD_REQUEST))
        } finally {
            kms.scheduleKeyDeletion(keyId, 7).successValue()
        }
    }

    @Test
    fun `sign a digest that verifies over the original message`() {
        val message = "hello there".toByteArray()
        val digest = Base64Blob.encode(MessageDigest.getInstance("SHA-256").digest(message))

        listOf(
            Triple(RSA_2048, RSASSA_PKCS1_V1_5_SHA_256, "SHA256withRSA"),
            Triple(ECC_NIST_P256, ECDSA_SHA_256, "SHA256withECDSA")
        ).forEach { (keySpec, algorithm, javaAlgorithm) ->
            val keyId = kms.createKey(keySpec, SIGN_VERIFY).successValue().KeyMetadata.KeyId

            try {
                val signed = kms.sign(keyId, digest, algorithm, MessageType = DIGEST).successValue()
                val publicKey = kms.getPublicKey(keyId).successValue().PublicKey

                assertThat(
                    "$algorithm",
                    Signature.getInstance(javaAlgorithm, BouncyCastleProvider()).run {
                        initVerify(
                            KeyFactory.getInstance(publicKeyAlgorithm(keySpec), BouncyCastleProvider())
                                .generatePublic(X509EncodedKeySpec(publicKey.decodedBytes()))
                        )
                        update(message)
                        verify(signed.Signature.decodedBytes())
                    },
                    equalTo(true)
                )

                val wrongLength = Base64Blob.encode(ByteArray(31))
                assertThat(
                    "$algorithm wrong length",
                    kms.sign(keyId, wrongLength, algorithm, MessageType = DIGEST).failureOrNull()?.status,
                    equalTo(BAD_REQUEST)
                )
            } finally {
                kms.scheduleKeyDeletion(keyId, 7).successValue()
            }
        }
    }

    @Test
    fun `ML-DSA sign-verify key lifecycle`() {
        val message1 = Base64Blob.encode("hello there")
        val message2 = Base64Blob.encode("General Kenobi!")

        val keyId = kms.createKey(ML_DSA_65, SIGN_VERIFY).successValue().KeyMetadata.KeyId

        try {
            assertThat(kms.describeKey(keyId).successValue().KeyMetadata.KeySpec, equalTo(ML_DSA_65))

            val signed = kms.sign(keyId, message1, ML_DSA_SHAKE_256).successValue()
            assertThat(signed.SigningAlgorithm, equalTo(ML_DSA_SHAKE_256))

            val verification = kms.verify(keyId, message1, signed.Signature, ML_DSA_SHAKE_256).successValue()
            assertThat(verification.SignatureValid, equalTo(true))

            val verificationFailure =
                kms.verify(keyId, message2, signed.Signature, ML_DSA_SHAKE_256).failureOrNull()
            assertThat(verificationFailure!!.status, equalTo(BAD_REQUEST))
        } finally {
            kms.scheduleKeyDeletion(keyId, 7).successValue()
        }
    }

    @Test
    fun `retrieve ML-DSA key for signing`() {
        val message = Base64Blob.encode("hello there")

        val keyId = kms.createKey(ML_DSA_65, SIGN_VERIFY).successValue().KeyMetadata.KeyId

        try {
            val signed = kms.sign(keyId, message, ML_DSA_SHAKE_256).successValue()
            val publicKey = kms.getPublicKey(keyId).successValue()

            assertThat(publicKey.SigningAlgorithms, equalTo(listOf(ML_DSA_SHAKE_256)))
            assertThat(
                mlDsaVerifies(publicKey.PublicKey, message.decodedBytes(), signed.Signature),
                equalTo(true)
            )
        } finally {
            kms.scheduleKeyDeletion(keyId, 7).successValue()
        }
    }

    @Test
    fun `sign a message larger than KMS accepts with ML-DSA external mu`() {
        val message = ByteArray(100_000) { it.toByte() }

        val keyId = kms.createKey(ML_DSA_65, SIGN_VERIFY).successValue().KeyMetadata.KeyId

        try {
            val publicKey = kms.getPublicKey(keyId).successValue().PublicKey
            val mu = externalMu(publicKey, message)

            val signed = kms.sign(keyId, mu, ML_DSA_SHAKE_256, MessageType = EXTERNAL_MU).successValue()

            assertThat(mlDsaVerifies(publicKey, message, signed.Signature), equalTo(true))

            val verification =
                kms.verify(keyId, mu, signed.Signature, ML_DSA_SHAKE_256, MessageType = EXTERNAL_MU).successValue()
            assertThat(verification.SignatureValid, equalTo(true))
        } finally {
            kms.scheduleKeyDeletion(keyId, 7).successValue()
        }
    }

    @Test
    fun `ML-DSA refuses messages that AWS refuses`() {
        val keyId = kms.createKey(ML_DSA_65, SIGN_VERIFY).successValue().KeyMetadata.KeyId

        try {
            listOf(
                RAW to ByteArray(4097),
                DIGEST to ByteArray(32),
                EXTERNAL_MU to ByteArray(63)
            ).forEach { (messageType, message) ->
                val failure = kms.sign(keyId, Base64Blob.encode(message), ML_DSA_SHAKE_256, MessageType = messageType)
                    .failureOrNull()
                assertThat("$messageType ${message.size} bytes", failure?.status, equalTo(BAD_REQUEST))
            }
        } finally {
            kms.scheduleKeyDeletion(keyId, 7).successValue()
        }
    }

    @Test
    fun `ML-KEM key decapsulates a secret encapsulated locally with its public key`() {
        val keyId = kms.createKey(ML_KEM_768, ENCAPSULATE_DECAPSULATE).successValue().KeyMetadata.KeyId

        try {
            val publicKey = kms.getPublicKey(keyId).successValue()
            assertThat(publicKey.KeySpec, equalTo(ML_KEM_768))
            assertThat(publicKey.KeyUsage, equalTo(ENCAPSULATE_DECAPSULATE))

            val local = KEM.getInstance("ML-KEM", BouncyCastleProvider())
                .newEncapsulator(
                    KeyFactory.getInstance("ML-KEM", BouncyCastleProvider())
                        .generatePublic(X509EncodedKeySpec(publicKey.PublicKey.decodedBytes()))
                )
                .encapsulate()

            val decapsulated = kms.decapsulate(keyId, Base64Blob.encode(local.encapsulation()), ML_KEM).successValue()

            assertThat(decapsulated.SharedSecret.decodedBytes().toList(), equalTo(local.key().encoded.toList()))
        } finally {
            kms.scheduleKeyDeletion(keyId, 7).successValue()
        }
    }

    @Test
    fun `ML-KEM key encapsulates a secret that it decapsulates`() {
        val keyId = kms.createKey(ML_KEM_768, ENCAPSULATE_DECAPSULATE).successValue().KeyMetadata.KeyId

        try {
            val encapsulated = kms.encapsulate(keyId, ML_KEM).successValue()
            assertThat(encapsulated.SharedSecret.decodedBytes().size, equalTo(32))
            assertThat(encapsulated.SharedSecretCiphertextBlob.decodedBytes().size, equalTo(1088))

            val decapsulated = kms.decapsulate(keyId, encapsulated.SharedSecretCiphertextBlob, ML_KEM).successValue()

            assertThat(decapsulated.SharedSecret, equalTo(encapsulated.SharedSecret))
        } finally {
            kms.scheduleKeyDeletion(keyId, 7).successValue()
        }
    }

    @Test
    fun `ML-KEM keys and signing keys refuse each other's operations`() {
        val kemKeyId = kms.createKey(ML_KEM_768, ENCAPSULATE_DECAPSULATE).successValue().KeyMetadata.KeyId
        val signingKeyId = kms.createKey(ML_DSA_65, SIGN_VERIFY).successValue().KeyMetadata.KeyId

        try {
            assertThat(
                kms.sign(kemKeyId, Base64Blob.encode("hello there"), ML_DSA_SHAKE_256).failureOrNull()!!.status,
                equalTo(BAD_REQUEST)
            )
            assertThat(kms.encapsulate(signingKeyId, ML_KEM).failureOrNull()!!.status, equalTo(BAD_REQUEST))
        } finally {
            kms.scheduleKeyDeletion(kemKeyId, 7).successValue()
            kms.scheduleKeyDeletion(signingKeyId, 7).successValue()
        }
    }

    @Test
    fun `create key with new KeySpec property`() {
        val keyId = kms.createKey(KeyUsage = SIGN_VERIFY, KeySpec = RSA_3072).successValue().KeyMetadata.KeyId

        try {
            assertThat(kms.getPublicKey(keyId).successValue().KeySpec, equalTo(RSA_3072))
        } finally {
            kms.scheduleKeyDeletion(keyId, 7).successValue()
        }
    }
}

private fun mlDsaVerifies(publicKey: Base64Blob, message: ByteArray, signature: Base64Blob) =
    Signature.getInstance("ML-DSA", BouncyCastleProvider()).run {
        initVerify(
            KeyFactory.getInstance("ML-DSA", BouncyCastleProvider())
                .generatePublic(X509EncodedKeySpec(publicKey.decodedBytes()))
        )
        update(message)
        verify(signature.decodedBytes())
    }

private fun externalMu(publicKey: Base64Blob, message: ByteArray): Base64Blob {
    val rawPublicKey = SubjectPublicKeyInfo.getInstance(publicKey.decodedBytes()).publicKeyData.bytes
    return Base64Blob.encode(shake256(shake256(rawPublicKey), byteArrayOf(0, 0), message))
}

private fun shake256(vararg parts: ByteArray) = SHAKEDigest(256).run {
    parts.forEach { update(it, 0, it.size) }
    ByteArray(64).also { doFinal(it, 0, it.size) }
}

private fun publicKeyAlgorithm(keySpec: KeySpec) = if (keySpec.value.startsWith("RSA")) "RSA" else "EC"
