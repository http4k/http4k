package org.http4k.connect.amazon.kms.model

import dev.forkhandles.values.NonBlankStringValueFactory
import dev.forkhandles.values.StringValue

class EncryptionAlgorithm private constructor(value: String) : StringValue(value) {
    companion object : NonBlankStringValueFactory<EncryptionAlgorithm>(::EncryptionAlgorithm) {
        @JvmField val SYMMETRIC_DEFAULT = of("SYMMETRIC_DEFAULT")

        @JvmField val RSAES_OAEP_SHA_1 = of("RSAES_OAEP_SHA_1")

        @JvmField val RSAES_OAEP_SHA_256 = of("RSAES_OAEP_SHA_256")

        @JvmField val SM2PKE = of("SM2PKE")
    }
}
