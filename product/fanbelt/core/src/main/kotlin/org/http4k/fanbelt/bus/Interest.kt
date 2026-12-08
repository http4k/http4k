package org.http4k.fanbelt.bus

import dev.forkhandles.values.NonBlankStringValueFactory
import dev.forkhandles.values.StringValue

/**
 * The part of a topic before its first `/`: its tenant, or `@job` for a job's topic.
 */
class Interest private constructor(value: String) : StringValue(value) {
    companion object : NonBlankStringValueFactory<Interest>(::Interest) {
        fun of(topic: Topic) = of(topic.value.substringBefore('/'))
    }
}
