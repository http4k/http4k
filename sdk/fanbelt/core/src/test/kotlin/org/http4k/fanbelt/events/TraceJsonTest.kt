package org.http4k.fanbelt.events

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import dev.forkhandles.values.StringValue
import dev.forkhandles.values.StringValueFactory
import org.http4k.core.ContentType.Companion.APPLICATION_JSON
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
import org.http4k.testing.Approver
import org.http4k.testing.JsonApprovalTest
import org.http4k.testing.assertApproved
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

private class Name private constructor(value: String) : StringValue(value) {
    companion object : StringValueFactory<Name>(::Name)
}

object Ci

@ExtendWith(JsonApprovalTest::class)
class TraceJsonTest {
    private val printed = StringBuilder()
    private val sink = AutoMarshallingEvents(ConfigurableMoshi(standardConfig().withFanbeltMappings().value(Name).done())) { printed.appendLine(it) }

    @Test
    fun `traces print as plain json through any json built with the fanbelt mappings, outcomes and tenant included`(approver: Approver) {
        sink(eventTenant(TenantId.of("acme"), Executed(OperationName.of("reserve"), "ann", null, Changes.of(Topic.of("seats")))))
        sink(eventTenant(TenantId.of("acme"), Executed(OperationName.of("reserve"), "bob", null, Rejected(FieldName.of("seat"), "Someone just took F12"))))
        sink(eventTenant(TenantId.of("acme"), Executed(OperationName.of("reserve"), "eve", null, Denied)))
        sink(eventTenant(TenantId.of("acme"), Executed(OperationName.of("reserve"), "mallory", null, Hidden)))

        approver.assertApproved(printed.lines().filter { it.isNotBlank() }.joinToString(",", "[", "]"), APPLICATION_JSON)
    }

    @Test
    fun `an actor that is an object prints as its name`(approver: Approver) {
        sink(Executed(OperationName.of("charge"), Ci, null, Changes.none()))

        approver.assertApproved(printed.toString().trim(), APPLICATION_JSON)
    }

    @Test
    fun `a refusal is written as the operation, who, what about, the rule and which refusal, and reads back`(approver: Approver) {
        val refused = OperationRefused(OperationName.of("knock"), "bob", "kitchen", StateName.of("enterable"), Hidden)
        val json = EventsJson.asFormatString(refused)

        approver.assertApproved(json, APPLICATION_JSON)
        assertThat(EventsJson.asA<OperationRefused>(json), equalTo(refused))
        assertThat(EventsJson.asA<OperationRefused>(json.replace("hidden", "denied")).refusal, equalTo(Denied))
    }

    @Test
    fun `a refused visit is written like a refused operation`(approver: Approver) {
        val refused = VisitRefused(VisitName.of("enter"), "bob", "kitchen", StateName.of("enterable"), Hidden)
        val json = EventsJson.asFormatString(refused)

        approver.assertApproved(json, APPLICATION_JSON)
        assertThat(EventsJson.asA<VisitRefused>(json), equalTo(refused))
    }
}
