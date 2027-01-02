package org.http4k.internal.cbom

import org.cyclonedx.model.component.crypto.enums.CryptoFunction
import org.cyclonedx.model.component.crypto.enums.CryptoFunction.DECAPSULATE
import org.cyclonedx.model.component.crypto.enums.CryptoFunction.DIGEST
import org.cyclonedx.model.component.crypto.enums.CryptoFunction.ENCAPSULATE
import org.cyclonedx.model.component.crypto.enums.CryptoFunction.GENERATE
import org.cyclonedx.model.component.crypto.enums.CryptoFunction.KEYGEN
import org.cyclonedx.model.component.crypto.enums.CryptoFunction.SIGN
import org.cyclonedx.model.component.crypto.enums.CryptoFunction.TAG
import org.cyclonedx.model.component.crypto.enums.CryptoFunction.VERIFY
import org.cyclonedx.model.component.crypto.enums.Primitive
import org.cyclonedx.model.component.crypto.enums.Primitive.DRBG
import org.cyclonedx.model.component.crypto.enums.Primitive.HASH
import org.cyclonedx.model.component.crypto.enums.Primitive.KEM
import org.cyclonedx.model.component.crypto.enums.Primitive.MAC
import org.cyclonedx.model.component.crypto.enums.Primitive.PKE
import org.cyclonedx.model.component.crypto.enums.Primitive.SIGNATURE
import org.cyclonedx.model.component.crypto.enums.ProtocolType

sealed interface CryptoKind {
    val bomRefPrefix: String
}

data class Algorithm(
    val primitive: Primitive,
    val functions: List<CryptoFunction>,
    val family: String? = null,
    val parameterSet: String? = null
) : CryptoKind {
    override val bomRefPrefix = "crypto/algorithm/"
}

data class Protocol(val type: ProtocolType) : CryptoKind {
    override val bomRefPrefix = "crypto/protocol/"
}

private val hash = listOf(DIGEST)
private val signing = listOf(SIGN, VERIFY)

enum class CryptoAlgorithm(val cbomName: String, val jdkNames: Set<String>, val kind: CryptoKind, val oid: String? = null) {
    MD5("MD5", setOf("MD5"), Algorithm(HASH, hash, "MD5"), "1.2.840.113549.2.5"),
    SHA_1("SHA-1", setOf("SHA-1", "SHA1", "SHA"), Algorithm(HASH, hash, "SHA-1"), "1.3.14.3.2.26"),
    SHA_256("SHA-256", setOf("SHA-256", "SHA256"), Algorithm(HASH, hash, "SHA-2", "256"), "2.16.840.1.101.3.4.2.1"),
    SHA_384("SHA-384", setOf("SHA-384", "SHA384"), Algorithm(HASH, hash, "SHA-2", "384"), "2.16.840.1.101.3.4.2.2"),
    SHA_512("SHA-512", setOf("SHA-512", "SHA512"), Algorithm(HASH, hash, "SHA-2", "512"), "2.16.840.1.101.3.4.2.3"),
    SHA_512_256("SHA-512/256", setOf("SHA-512/256"), Algorithm(HASH, hash, "SHA-2", "512/256"), "2.16.840.1.101.3.4.2.6"),
    HMAC_SHA_256("HMAC-SHA-256", setOf("HmacSHA256"), Algorithm(MAC, listOf(TAG), "HMAC", "256"), "1.2.840.113549.2.9"),
    SECURE_RANDOM("SecureRandom", setOf("SecureRandom"), Algorithm(DRBG, listOf(GENERATE))),
    RSA("RSA", setOf("RSA"), Algorithm(PKE, listOf(KEYGEN)), "1.2.840.113549.1.1.1"),
    RSASSA_PKCS1_SHA_256("RSASSA-PKCS1-v1_5-SHA-256", setOf("SHA256withRSA"), Algorithm(SIGNATURE, signing, "RSASSA-PKCS1", "256"), "1.2.840.113549.1.1.11"),
    RSASSA_PKCS1_SHA_384("RSASSA-PKCS1-v1_5-SHA-384", setOf("SHA384withRSA"), Algorithm(SIGNATURE, signing, "RSASSA-PKCS1", "384"), "1.2.840.113549.1.1.12"),
    RSASSA_PKCS1_SHA_512("RSASSA-PKCS1-v1_5-SHA-512", setOf("SHA512withRSA"), Algorithm(SIGNATURE, signing, "RSASSA-PKCS1", "512"), "1.2.840.113549.1.1.13"),
    RSASSA_PKCS1_RAW("RSASSA-PKCS1-v1_5", setOf("NONEwithRSA"), Algorithm(SIGNATURE, signing, "RSASSA-PKCS1")),
    RSASSA_PSS_SHA_256("RSASSA-PSS-SHA-256", setOf("SHA256withRSA/PSS"), Algorithm(SIGNATURE, signing, "RSASSA-PSS", "256"), "1.2.840.113549.1.1.10"),
    RSASSA_PSS_SHA_384("RSASSA-PSS-SHA-384", setOf("SHA384withRSA/PSS"), Algorithm(SIGNATURE, signing, "RSASSA-PSS", "384"), "1.2.840.113549.1.1.10"),
    RSASSA_PSS_SHA_512("RSASSA-PSS-SHA-512", setOf("SHA512withRSA/PSS"), Algorithm(SIGNATURE, signing, "RSASSA-PSS", "512"), "1.2.840.113549.1.1.10"),
    RSASSA_PSS_RAW("RSASSA-PSS", setOf("RAWRSASSA-PSS", "RSASSA-PSS"), Algorithm(SIGNATURE, signing, "RSASSA-PSS"), "1.2.840.113549.1.1.10"),
    EC("EC", setOf("EC", "ECDSA"), Algorithm(SIGNATURE, listOf(KEYGEN), "ECDSA"), "1.2.840.10045.2.1"),
    ECDSA_SHA_256("ECDSA-SHA-256", setOf("SHA256withECDSA", "SHA256withECDSAinP1363Format"), Algorithm(SIGNATURE, signing, "ECDSA", "256"), "1.2.840.10045.4.3.2"),
    ECDSA_SHA_384("ECDSA-SHA-384", setOf("SHA384withECDSA", "SHA384withECDSAinP1363Format"), Algorithm(SIGNATURE, signing, "ECDSA", "384"), "1.2.840.10045.4.3.3"),
    ECDSA_SHA_512("ECDSA-SHA-512", setOf("SHA512withECDSA"), Algorithm(SIGNATURE, signing, "ECDSA", "512"), "1.2.840.10045.4.3.4"),
    ECDSA_RAW("ECDSA", setOf("NONEwithECDSA"), Algorithm(SIGNATURE, signing, "ECDSA")),
    ED25519("Ed25519", setOf("Ed25519"), Algorithm(SIGNATURE, signing, "EdDSA", "Ed25519"), "1.3.101.112"),
    ML_DSA("ML-DSA", setOf("ML-DSA"), Algorithm(SIGNATURE, listOf(KEYGEN) + signing, "ML-DSA")),
    ML_DSA_EXTERNAL_MU("ML-DSA-external-mu", setOf("ML-DSA-EXTERNAL-MU"), Algorithm(SIGNATURE, signing, "ML-DSA")),
    ML_KEM("ML-KEM", setOf("ML-KEM"), Algorithm(KEM, listOf(KEYGEN, ENCAPSULATE, DECAPSULATE), "ML-KEM")),
    TLS("TLS", setOf("TLS"), Protocol(ProtocolType.TLS));

    val bomRef = kind.bomRefPrefix + cbomName.lowercase().replace(Regex("[^a-z0-9]+"), "-")

    companion object {
        fun withJdkName(name: String) = entries.find { name in it.jdkNames }

        fun named(name: String) = entries.find { it.cbomName == name }
            ?: throw IllegalArgumentException("$name is not in the crypto algorithm catalogue")
    }
}
