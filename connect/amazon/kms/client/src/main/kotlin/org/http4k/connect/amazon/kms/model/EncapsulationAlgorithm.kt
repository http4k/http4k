package org.http4k.connect.amazon.kms.model

import dev.forkhandles.values.NonBlankStringValueFactory
import dev.forkhandles.values.StringValue

class EncapsulationAlgorithm private constructor(value: String) : StringValue(value) {
    companion object : NonBlankStringValueFactory<EncapsulationAlgorithm>(::EncapsulationAlgorithm) {
        @JvmField val ML_KEM = of("ML_KEM")
    }
}
