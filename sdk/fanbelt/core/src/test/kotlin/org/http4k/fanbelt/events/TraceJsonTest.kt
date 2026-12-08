package org.http4k.fanbelt.events

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import dev.forkhandles.values.StringValue
import dev.forkhandles.values.StringValueFactory
import org.http4k.events.AutoMarshallingEvents
import org.http4k.fanbelt.bus.Topic
import org.http4k.fanbelt.feature.Changes
import org.http4k.fanbelt.feature.Denied
import org.http4k.fanbelt.feature.Hidden
import org.http4k.fanbelt.feature.OperationName
import org.http4k.fanbelt.feature.OperationRefused
import org.http4k.fanbelt.feature.Rejected
import org.http4k.fanbelt.feature.VisitName
import org.http4k.fanbelt.feature.VisitRefused
import org.http4k.fanbelt.input.FieldName
import org.http4k.fanbelt.state.StateName
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.fanbelt.withFanbeltMappings
import org.http4k.format.ConfigurableMoshi
import org.http4k.format.standardConfig
import org.http4k.format.value
import org.junit.jupiter.api.Test

private class Name private constructor(value: String) : StringValue(value) {
    companion object : StringValueFactory<Name>(::Name)
}

object Ci

class TraceJsonTest {
    private val printed = StringBuilder()
    private val sink = AutoMarshallingEvents(ConfigurableMoshi(standardConfig().withFanbeltMappings().value(Name).done())) { printed.appendLine(it) }

    @Test
    fun `traces print as plain json through any json built with the fanbelt mappings, outcomes and tenant included`() {
        sink(eventTenant(TenantId.of("acme"), Executed(OperationName.of("reserve"), "ann", null, Changes.of(Topic.of("seats")))))
        sink(eventTenant(TenantId.of("acme"), Executed(OperationName.of("reserve"), "bob", null, Rejected(FieldName.of("seat"), "Someone just took F12"))))
        sink(eventTenant(TenantId.of("acme"), Executed(OperationName.of("reserve"), "eve", null, Denied)))
        sink(eventTenant(TenantId.of("acme"), Executed(OperationName.of("reserve"), "mallory", null, Hidden)))

        assertThat(printed.lines().filter { it.isNotBlank() }, equalTo(listOf(
            """{"event":{"operation":"reserve","actor":"ann","outcome":{"type":"changes","topics":["seats"],"result":{}}},"metadata":{"tenant":"acme"}}""",
            """{"event":{"operation":"reserve","actor":"bob","outcome":{"type":"rejected","errors":{"seat":"Someone just took F12"}}},"metadata":{"tenant":"acme"}}""",
            """{"event":{"operation":"reserve","actor":"eve","outcome":{"type":"denied"}},"metadata":{"tenant":"acme"}}""",
            """{"event":{"operation":"reserve","actor":"mallory","outcome":{"type":"hidden"}},"metadata":{"tenant":"acme"}}""",
        )))
    }

    @Test
    fun `an actor that is an object prints as its name`() {
        sink(Executed(OperationName.of("charge"), Ci, null, Changes.none()))

        assertThat(printed.toString().trim(), equalTo("""{"operation":"charge","actor":"Ci","outcome":{"type":"changes","topics":[],"result":{}}}"""))
    }

    @Test
    fun `a refusal is written as the operation, who, what about, the rule and which refusal, and reads back`() {
        val refused = OperationRefused(OperationName.of("knock"), "bob", "kitchen", StateName.of("enterable"), Hidden)
        val json = """{"operation":"knock","actor":"bob","key":"kitchen","rule":"enterable","refusal":"hidden"}"""

        assertThat(EventsJson.asFormatString(refused), equalTo(json))
        assertThat(EventsJson.asA<OperationRefused>(json), equalTo(refused))
        assertThat(EventsJson.asA<OperationRefused>(json.replace("hidden", "denied")).refusal, equalTo(Denied))
    }

    @Test
    fun `a refused visit is written like a refused operation`() {
        val refused = VisitRefused(VisitName.of("enter"), "bob", "kitchen", StateName.of("enterable"), Hidden)
        val json = """{"visit":"enter","actor":"bob","key":"kitchen","rule":"enterable","refusal":"hidden"}"""

        assertThat(EventsJson.asFormatString(refused), equalTo(json))
        assertThat(EventsJson.asA<VisitRefused>(json), equalTo(refused))
    }
}
