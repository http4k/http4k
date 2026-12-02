package org.http4k.connect.amazon.kms.model

import dev.forkhandles.values.NonBlankStringValueFactory
import dev.forkhandles.values.StringValue

class CustomerMasterKeySpec private constructor(value: String) : StringValue(value) {
    companion object : NonBlankStringValueFactory<CustomerMasterKeySpec>(::CustomerMasterKeySpec) {
        @JvmField val RSA_2048 = of("RSA_2048")

        @JvmField val RSA_3072 = of("RSA_3072")

        @JvmField val RSA_4096 = of("RSA_4096")

        @JvmField val ECC_NIST_P256 = of("ECC_NIST_P256")

        @JvmField val ECC_NIST_P384 = of("ECC_NIST_P384")

        @JvmField val ECC_NIST_P521 = of("ECC_NIST_P521")

        @JvmField val ECC_SECG_P256K1 = of("ECC_SECG_P256K1")

        @JvmField val SYMMETRIC_DEFAULT = of("SYMMETRIC_DEFAULT")
    }
}
