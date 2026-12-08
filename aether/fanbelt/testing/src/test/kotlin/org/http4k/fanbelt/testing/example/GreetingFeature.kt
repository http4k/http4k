package org.http4k.fanbelt.testing.example

import dev.forkhandles.values.NonBlankStringValueFactory
import dev.forkhandles.values.StringValue
import org.http4k.fanbelt.feature.Allowed
import org.http4k.fanbelt.feature.Changes
import org.http4k.fanbelt.feature.Denied
import org.http4k.fanbelt.feature.Feature
import org.http4k.fanbelt.feature.Hidden
import org.http4k.fanbelt.feature.Rejected
import org.http4k.fanbelt.input.FieldName
import org.http4k.fanbelt.state.topic
import org.http4k.fanbelt.store.Identified
import org.http4k.fanbelt.store.Table
import org.http4k.fanbelt.store.TableName

class PersonName private constructor(value: String) : StringValue(value) {
    companion object : NonBlankStringValueFactory<PersonName>(::PersonName)
}

class GreetingId private constructor(value: String) : StringValue(value) {
    companion object : NonBlankStringValueFactory<GreetingId>(::GreetingId) {
        val THE = of("the")
    }
}

data class Greeting(val text: String, val by: PersonName, override val id: GreetingId = GreetingId.THE) : Identified<GreetingId>

object GreetingFeature : Feature<Table<GreetingId, Greeting>, PersonName>({ it(GREETINGS, Greeting::class) }) {
    val greeting by state { it.get(GreetingId.THE) }

    val setter by rule { ctx, person -> if (ctx.read(greeting)?.by == person) Allowed(Unit) else Denied }

    val say by operation { greetings, person, text: String ->
        if (text.isBlank()) return@operation Rejected(FieldName.of("text"), "Say something")
        greetings.delete(GreetingId.THE)
        greetings.insert(Greeting(text.trim(), person))
        Changes.of(greeting.topic())
    }

    val clear by operation(setter) { greetings, _, _ ->
        greetings.delete(GreetingId.THE)
        Changes.of(greeting.topic())
    }

    val shareable by rule { ctx, _ -> ctx.read(greeting)?.let(::Allowed) ?: Hidden }

    val share by operation { greetings, _, _: Unit ->
        greetings.get(GreetingId.THE)?.let { Changes.of(emptySet(), it.text) } ?: Rejected(FieldName.of("text"), "Nothing to share")
    }

    val watching by presence(PersonName)

    val arrive by visit { scope, person -> scope.join(watching, person) }
}

val GREETINGS = TableName.of("greeting")
