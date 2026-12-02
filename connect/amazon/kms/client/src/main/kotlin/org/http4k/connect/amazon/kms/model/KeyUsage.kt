package org.http4k.connect.amazon.kms.model

import dev.forkhandles.values.NonBlankStringValueFactory
import dev.forkhandles.values.StringValue

class KeyUsage private constructor(value: String) : StringValue(value) {
    companion object : NonBlankStringValueFactory<KeyUsage>(::KeyUsage) {
        @JvmField val SIGN_VERIFY = of("SIGN_VERIFY")

        @JvmField val ENCRYPT_DECRYPT = of("ENCRYPT_DECRYPT")
    }
}
