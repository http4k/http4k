package org.http4k.fanbelt.presence

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import io.opentelemetry.api.common.AttributeKey.booleanKey
import io.opentelemetry.api.common.AttributeKey.stringKey
import org.http4k.fanbelt.Cell
import org.http4k.fanbelt.Tracing
import org.http4k.fanbelt.Who
import org.http4k.fanbelt.feature.Feature
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.store.memory.InMemoryDocumentStorage
import org.http4k.fanbelt.store.recordTenant
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.fanbelt.testing.infrastructure.TestScheduler
import org.junit.jupiter.api.Test

class PresenceTracingTest {
    private object Sheet : Feature<Unit, Unit>({}) {
        val cursor by presence(Who, carrying = Cell)
    }

    private val tracing = Tracing()
    private val storage = InMemoryDocumentStorage().apply { recordTenant(TenantId.of("acme")) }
    private val acme = AppInfra(AppRuntime(scheduler = TestScheduler(), openTelemetry = tracing.openTelemetry)) { storage }
        .apply { start() }
        .scope(TenantId.of("acme"))

    @Test
    fun `joining a presence runs in a span inside the request, with its tenant and presence`() {
        val request = tracing.inRequest { acme.join(Sheet.cursor, Who.of("ann")) }

        val join = tracing.finished.single { it.name == "presence join cursor" }
        assertThat(join.traceId to join.parentSpanId, equalTo(request.spanContext.traceId to request.spanContext.spanId))
        assertThat(join.attributes.get(stringKey("fanbelt.tenant")), equalTo("acme"))
        assertThat(join.attributes.get(stringKey("fanbelt.presence")), equalTo("cursor"))
    }

    @Test
    fun `carrying a value records whether the member was present to carry it`() {
        tracing.inRequest {
            acme.carry(Sheet.cursor, Who.of("bob"), Cell.of("A1"))
            acme.join(Sheet.cursor, Who.of("ann"))
            acme.carry(Sheet.cursor, Who.of("ann"), Cell.of("B2"))
        }

        assertThat(
            tracing.finished.filter { it.name == "presence carry cursor" }.map { it.attributes.get(booleanKey("fanbelt.present")) },
            equalTo(listOf(false, true))
        )
    }
}
