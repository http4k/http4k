package org.http4k.connect.amazon.kms

import org.http4k.connect.amazon.core.model.ARN
import org.http4k.connect.amazon.core.model.KMSKeyId
import org.http4k.connect.amazon.kms.KMSKeySpec.Companion.KMS_KEY_SPECS
import org.http4k.connect.amazon.kms.model.KeySpec
import org.http4k.connect.amazon.kms.model.KeyUsage
import org.http4k.connect.model.Base64Blob
import org.http4k.connect.model.Timestamp
import java.security.Provider
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.security.spec.KeySpec as JKeySpec

data class StoredCMK(
    val keyId: KMSKeyId,
    val arn: ARN,
    val keyUsage: KeyUsage,
    val keySpec: KeySpec,
    val privateKeyContent: EncryptionKeyContent?,
    val publicKeyContent: EncryptionKeyContent?,
    val deletion: Timestamp? = null
)

data class EncryptionKeyContent(
    val format: String,
    val encoded: Base64Blob
)

val EncryptionKeyContent.keySpec: JKeySpec
    get() = when (format) {
        "PKCS#8" -> PKCS8EncodedKeySpec(encoded.decodedBytes())
        "X.509" -> X509EncodedKeySpec(encoded.decodedBytes())
        else -> error("Unsupported format: $format")
    }

val StoredCMK.spec
    get() = KMS_KEY_SPECS.getValue(keySpec)

val StoredCMK.signingAlgorithms
    get() = spec.signingAlgorithms

private fun StoredCMK.keyFactory(crypto: Provider) = spec.keyFactory(crypto)

fun StoredCMK.loadPublicKey(crypto: Provider) = publicKeyContent?.keySpec
    ?.let { keyFactory(crypto)?.generatePublic(it) }

fun StoredCMK.loadPrivateKey(crypto: Provider) = privateKeyContent?.keySpec
    ?.let { keyFactory(crypto)?.generatePrivate(it) }
