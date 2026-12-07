package org.http4k.fanbelt.feature

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import dev.forkhandles.values.IntValue
import dev.forkhandles.values.IntValueFactory
import dev.forkhandles.values.StringValue
import dev.forkhandles.values.ValueFactory
import dev.forkhandles.values.between
import dev.forkhandles.values.length
import org.http4k.fanbelt.feature.Rejected
import org.http4k.fanbelt.input.FieldName
import org.junit.jupiter.api.Test

class CheckTest {
    private enum class Colour { Red, Green }

    private class Quantity private constructor(value: Int) : IntValue(value) {
        companion object : IntValueFactory<Quantity>(::Quantity, (1..10).between)
    }

    private class Title private constructor(value: String) : StringValue(value) {
        companion object : ValueFactory<Title, String>(::Title, (1..5).length, String::trim)
    }

    private val field = FieldName.of("colour")
    private val title = FieldName.of("title")
    private val quantity = FieldName.of("quantity")

    @Test
    fun `an enum is checked by name, ignoring case and surrounding space, and anything else is an error on the field`() {
        assertThat(field.check<Colour>(" green ", "Pick red or green"), equalTo(Valid(Colour.Green)))
        assertThat(field.check<Colour>("blue", "Pick red or green"), equalTo(Rejected(mapOf(field to "Pick red or green"))))
    }

    @Test
    fun `a typed value is checked against its value type without parsing`() {
        assertThat(quantity.check(Quantity, 3, "Between 1 and 10"), equalTo(Valid(Quantity.of(3))))
        assertThat(quantity.check(Quantity, 11, "Between 1 and 10"), equalTo(Rejected(mapOf(quantity to "Between 1 and 10"))))
    }

    @Test
    fun `text goes through the value type's own parsing, so a title that trims is checked trimmed`() {
        assertThat(title.check(Title, "  hi  ", "Up to 5 characters"), equalTo(Valid(Title.of("hi"))))
        assertThat(title.check(Title, "   ", "Up to 5 characters"), equalTo(Rejected(mapOf(title to "Up to 5 characters"))))
    }

    @Test
    fun `two valid checks combine into one value`() {
        val order = title.check(Title, "Milk", "Too long").zip(quantity.check(Quantity, 2, "1 to 10")) { title, quantity -> "${quantity.value} ${title.value}" }

        assertThat(order, equalTo<Validated<String>>(Valid("2 Milk")))
    }

    @Test
    fun `a combined check is refused with each field's error`() {
        val tooLong = title.check(Title, "Bananas", "Too long")
        val tooMany = quantity.check(Quantity, 11, "1 to 10")
        val fine = quantity.check(Quantity, 2, "1 to 10")

        assertThat(tooLong.zip(fine) { _, _ -> }, equalTo<Validated<Unit>>(Rejected(title, "Too long")))
        assertThat(tooLong.zip(tooMany) { _, _ -> }, equalTo<Validated<Unit>>(Rejected(mapOf(title to "Too long", quantity to "1 to 10"))))
    }

    @Test
    fun `orElse hands back the value, or the refusal to return`() {
        fun named(raw: String): Outcome<String> = Changes.of(emptySet(), title.check(Title, raw, "Too long").orElse { return it }.value)

        assertThat(named("Milk"), equalTo<Outcome<String>>(Changes.of(emptySet(), "Milk")))
        assertThat(named("Bananas"), equalTo<Outcome<String>>(Rejected(title, "Too long")))
    }
}
