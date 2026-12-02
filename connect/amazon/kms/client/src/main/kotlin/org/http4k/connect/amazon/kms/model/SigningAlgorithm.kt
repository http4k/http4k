package org.http4k.connect.amazon.kms.model

import dev.forkhandles.values.NonBlankStringValueFactory
import dev.forkhandles.values.StringValue

class SigningAlgorithm private constructor(value: String) : StringValue(value) {
    companion object : NonBlankStringValueFactory<SigningAlgorithm>(::SigningAlgorithm) {
        @JvmField val RSASSA_PSS_SHA_256 = of("RSASSA_PSS_SHA_256")

        @JvmField val RSASSA_PSS_SHA_384 = of("RSASSA_PSS_SHA_384")

        @JvmField val RSASSA_PSS_SHA_512 = of("RSASSA_PSS_SHA_512")

        @JvmField val RSASSA_PKCS1_V1_5_SHA_256 = of("RSASSA_PKCS1_V1_5_SHA_256")

        @JvmField val RSASSA_PKCS1_V1_5_SHA_384 = of("RSASSA_PKCS1_V1_5_SHA_384")

        @JvmField val RSASSA_PKCS1_V1_5_SHA_512 = of("RSASSA_PKCS1_V1_5_SHA_512")

        @JvmField val ECDSA_SHA_256 = of("ECDSA_SHA_256")

        @JvmField val ECDSA_SHA_384 = of("ECDSA_SHA_384")

        @JvmField val ECDSA_SHA_512 = of("ECDSA_SHA_512")

        @JvmField val ED25519_SHA_512 = of("ED25519_SHA_512")

        @JvmField val ED25519_PH_SHA_512 = of("ED25519_PH_SHA_512")

        @JvmField val SM2DSA = of("SM2DSA")

        @JvmField val ML_DSA_SHAKE_256 = of("ML_DSA_SHAKE_256")
    }
}
