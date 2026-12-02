package org.http4k.connect.amazon.kms

import org.http4k.connect.amazon.kms.model.CustomerMasterKeySpec
import org.http4k.connect.amazon.kms.model.SigningAlgorithm
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Provider
import java.security.SecureRandom

sealed class KMSKeySpec(val signingAlgorithms: List<SigningAlgorithm>) {
    abstract fun keyPair(crypto: Provider, random: SecureRandom): KeyPair?

    abstract fun keyFactory(crypto: Provider): KeyFactory?

    companion object {
        val KMS_KEY_SPECS = mapOf(
            CustomerMasterKeySpec.RSA_2048 to RSA(2048),
            CustomerMasterKeySpec.RSA_3072 to RSA(3072),
            CustomerMasterKeySpec.RSA_4096 to RSA(4096),
            CustomerMasterKeySpec.ECC_NIST_P256 to ECDSA(256, SigningAlgorithm.ECDSA_SHA_256),
            CustomerMasterKeySpec.ECC_NIST_P384 to ECDSA(384, SigningAlgorithm.ECDSA_SHA_384),
            CustomerMasterKeySpec.ECC_NIST_P521 to ECDSA(521, SigningAlgorithm.ECDSA_SHA_512),
            CustomerMasterKeySpec.ECC_SECG_P256K1 to NoKeyPair,
            CustomerMasterKeySpec.SYMMETRIC_DEFAULT to NoKeyPair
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
        )
    ) {
        override fun keyPair(crypto: Provider, random: SecureRandom): KeyPair =
            KeyPairGenerator.getInstance("RSA").apply { initialize(bits, random) }.generateKeyPair()

        override fun keyFactory(crypto: Provider): KeyFactory = KeyFactory.getInstance("RSA", crypto)
    }

    class ECDSA(private val bits: Int, algorithm: SigningAlgorithm) : KMSKeySpec(listOf(algorithm)) {
        override fun keyPair(crypto: Provider, random: SecureRandom): KeyPair =
            KeyPairGenerator.getInstance("ECDSA", crypto).apply { initialize(bits, random) }.generateKeyPair()

        override fun keyFactory(crypto: Provider): KeyFactory = KeyFactory.getInstance("ECDSA", crypto)
    }

    data object NoKeyPair : KMSKeySpec(emptyList()) {
        override fun keyPair(crypto: Provider, random: SecureRandom) = null

        override fun keyFactory(crypto: Provider) = null
    }
}
