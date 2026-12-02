package org.http4k.connect.amazon.kms

import org.bouncycastle.jcajce.spec.MLDSAParameterSpec
import org.bouncycastle.jcajce.spec.MLKEMParameterSpec
import org.http4k.connect.amazon.kms.model.KeySpec
import org.http4k.connect.amazon.kms.model.MessageType
import org.http4k.connect.amazon.kms.model.MessageType.Companion.DIGEST
import org.http4k.connect.amazon.kms.model.MessageType.Companion.EXTERNAL_MU
import org.http4k.connect.amazon.kms.model.MessageType.Companion.RAW
import org.http4k.connect.amazon.kms.model.SigningAlgorithm
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.Provider
import java.security.PublicKey
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import javax.crypto.KEM

sealed class KMSKeySpec(val signingAlgorithms: List<SigningAlgorithm>, val messageTypes: Set<MessageType>) {
    abstract fun keyPair(crypto: Provider, random: SecureRandom): KeyPair?

    abstract fun keyFactory(crypto: Provider): KeyFactory?

    companion object {
        val KMS_KEY_SPECS = mapOf(
            KeySpec.RSA_2048 to RSA(2048),
            KeySpec.RSA_3072 to RSA(3072),
            KeySpec.RSA_4096 to RSA(4096),
            KeySpec.ECC_NIST_P256 to ECDSA("secp256r1", SigningAlgorithm.ECDSA_SHA_256),
            KeySpec.ECC_NIST_P384 to ECDSA("secp384r1", SigningAlgorithm.ECDSA_SHA_384),
            KeySpec.ECC_NIST_P521 to ECDSA("secp521r1", SigningAlgorithm.ECDSA_SHA_512),
            KeySpec.ECC_SECG_P256K1 to ECDSA("secp256k1", SigningAlgorithm.ECDSA_SHA_256),
            KeySpec.ML_DSA_44 to ML_DSA(MLDSAParameterSpec.ml_dsa_44),
            KeySpec.ML_DSA_65 to ML_DSA(MLDSAParameterSpec.ml_dsa_65),
            KeySpec.ML_DSA_87 to ML_DSA(MLDSAParameterSpec.ml_dsa_87),
            KeySpec.ML_KEM_512 to ML_KEM(MLKEMParameterSpec.ml_kem_512),
            KeySpec.ML_KEM_768 to ML_KEM(MLKEMParameterSpec.ml_kem_768),
            KeySpec.ML_KEM_1024 to ML_KEM(MLKEMParameterSpec.ml_kem_1024),
            KeySpec.SYMMETRIC_DEFAULT to NoKeyPair
        )
    }

    class RSA(private val bits: Int) : KMSKeySpec(
        listOf(
            SigningAlgorithm.RSASSA_PKCS1_V1_5_SHA_256,
            SigningAlgorithm.RSASSA_PKCS1_V1_5_SHA_384,
            SigningAlgorithm.RSASSA_PKCS1_V1_5_SHA_512,
            SigningAlgorithm.RSASSA_PSS_SHA_256,
            SigningAlgorithm.RSASSA_PSS_SHA_384,
            SigningAlgorithm.RSASSA_PSS_SHA_512
        ),
        setOf(RAW, DIGEST)
    ) {
        override fun keyPair(crypto: Provider, random: SecureRandom): KeyPair =
            KeyPairGenerator.getInstance("RSA").apply { initialize(bits, random) }.generateKeyPair()

        override fun keyFactory(crypto: Provider): KeyFactory = KeyFactory.getInstance("RSA", crypto)
    }

    class ECDSA(private val curve: String, algorithm: SigningAlgorithm) :
        KMSKeySpec(listOf(algorithm), setOf(RAW, DIGEST)) {
        override fun keyPair(crypto: Provider, random: SecureRandom): KeyPair =
            KeyPairGenerator.getInstance("ECDSA", crypto).apply { initialize(ECGenParameterSpec(curve), random) }.generateKeyPair()

        override fun keyFactory(crypto: Provider): KeyFactory = KeyFactory.getInstance("ECDSA", crypto)
    }

    class ML_DSA(private val parameters: MLDSAParameterSpec) :
        KMSKeySpec(listOf(SigningAlgorithm.ML_DSA_SHAKE_256), setOf(RAW, EXTERNAL_MU)) {
        override fun keyPair(crypto: Provider, random: SecureRandom): KeyPair =
            KeyPairGenerator.getInstance("ML-DSA", crypto).apply { initialize(parameters, random) }.generateKeyPair()

        override fun keyFactory(crypto: Provider): KeyFactory = KeyFactory.getInstance("ML-DSA", crypto)
    }

    class ML_KEM(private val parameters: MLKEMParameterSpec) : KMSKeySpec(emptyList(), emptySet()) {
        override fun keyPair(crypto: Provider, random: SecureRandom): KeyPair =
            KeyPairGenerator.getInstance("ML-KEM", crypto).apply { initialize(parameters, random) }.generateKeyPair()

        override fun keyFactory(crypto: Provider): KeyFactory = KeyFactory.getInstance("ML-KEM", crypto)

        fun encapsulate(key: PublicKey, crypto: Provider, random: SecureRandom): KEM.Encapsulated =
            KEM.getInstance("ML-KEM", crypto).newEncapsulator(key, random).encapsulate()

        fun decapsulate(key: PrivateKey, ciphertext: ByteArray, crypto: Provider): ByteArray =
            KEM.getInstance("ML-KEM", crypto).newDecapsulator(key).decapsulate(ciphertext).encoded
    }

    data object NoKeyPair : KMSKeySpec(emptyList(), emptySet()) {
        override fun keyPair(crypto: Provider, random: SecureRandom) = null

        override fun keyFactory(crypto: Provider) = null
    }
}
