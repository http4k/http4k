package org.http4k.connect.amazon.kms.model

import dev.forkhandles.values.NonBlankStringValueFactory
import dev.forkhandles.values.StringValue

class MessageType private constructor(value: String) : StringValue(value) {
    companion object : NonBlankStringValueFactory<MessageType>(::MessageType) {
        @JvmField val RAW = of("RAW")

        @JvmField val DIGEST = of("DIGEST")

        @JvmField val EXTERNAL_MU = of("EXTERNAL_MU")
    }
}
