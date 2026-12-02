package org.http4k.connect.amazon.kms.model

import dev.forkhandles.values.NonBlankStringValueFactory
import dev.forkhandles.values.StringValue

class KeyUsage private constructor(value: String) : StringValue(value) {
    companion object : NonBlankStringValueFactory<KeyUsage>(::KeyUsage) {
        @JvmField val SIGN_VERIFY = of("SIGN_VERIFY")

        @JvmField val ENCRYPT_DECRYPT = of("ENCRYPT_DECRYPT")

        @JvmField val GENERATE_VERIFY_MAC = of("GENERATE_VERIFY_MAC")

        @JvmField val KEY_AGREEMENT = of("KEY_AGREEMENT")

        @JvmField val ENCAPSULATE_DECAPSULATE = of("ENCAPSULATE_DECAPSULATE")
    }
}
