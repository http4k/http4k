package org.http4k.connect.amazon.kms.model

import dev.forkhandles.values.NonBlankStringValueFactory
import dev.forkhandles.values.StringValue

class KeySpec private constructor(value: String) : StringValue(value) {
    companion object : NonBlankStringValueFactory<KeySpec>(::KeySpec) {
        @JvmField val RSA_2048 = of("RSA_2048")

        @JvmField val RSA_3072 = of("RSA_3072")

        @JvmField val RSA_4096 = of("RSA_4096")

        @JvmField val ECC_NIST_P256 = of("ECC_NIST_P256")

        @JvmField val ECC_NIST_P384 = of("ECC_NIST_P384")

        @JvmField val ECC_NIST_P521 = of("ECC_NIST_P521")

        @JvmField val ECC_SECG_P256K1 = of("ECC_SECG_P256K1")

        @JvmField val ECC_NIST_EDWARDS25519 = of("ECC_NIST_EDWARDS25519")

        @JvmField val SYMMETRIC_DEFAULT = of("SYMMETRIC_DEFAULT")

        @JvmField val HMAC_224 = of("HMAC_224")

        @JvmField val HMAC_256 = of("HMAC_256")

        @JvmField val HMAC_384 = of("HMAC_384")

        @JvmField val HMAC_512 = of("HMAC_512")

        @JvmField val SM2 = of("SM2")

        @JvmField val ML_DSA_44 = of("ML_DSA_44")

        @JvmField val ML_DSA_65 = of("ML_DSA_65")

        @JvmField val ML_DSA_87 = of("ML_DSA_87")

        @JvmField val ML_KEM_512 = of("ML_KEM_512")

        @JvmField val ML_KEM_768 = of("ML_KEM_768")

        @JvmField val ML_KEM_1024 = of("ML_KEM_1024")
    }
}

@Deprecated("AWS renamed CustomerMasterKeySpec to KeySpec", ReplaceWith("KeySpec"))
typealias CustomerMasterKeySpec = KeySpec
