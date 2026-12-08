package org.http4k.fanbelt.state

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import io.opentelemetry.api.common.AttributeKey.stringKey
import org.http4k.fanbelt.Tracing
import org.http4k.fanbelt.feature.ActorKey
import org.http4k.fanbelt.feature.Allowed
import org.http4k.fanbelt.feature.Denied
import org.http4k.fanbelt.feature.Feature
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.store.memory.InMemoryDocumentStorage
import org.http4k.fanbelt.store.recordTenant
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.fanbelt.testing.infrastructure.TestScheduler
import org.junit.jupiter.api.Test

class ReadTracingTest {
    private object Notes : Feature<Unit, String>({}) {
        val count by state { _ -> 3 }
        val pinboard by rule { _, reader -> if (reader == "sam") Allowed("pinned") else Denied }
    }

    private val tracing = Tracing()
    private val storage = InMemoryDocumentStorage().apply { recordTenant(TenantId.of("acme")) }
    private val acme = AppInfra(AppRuntime(scheduler = TestScheduler(), openTelemetry = tracing.openTelemetry)) { storage }
        .apply { start() }
        .scope(TenantId.of("acme"))

    @Test
    fun `a state read runs in a span named for the state, inside the request, with its tenant`() {
        val request = tracing.inRequest { acme.read(Notes.count) }

        val read = tracing.finished.single { it.name == "read count" }
        assertThat(read.traceId to read.parentSpanId, equalTo(request.spanContext.traceId to request.spanContext.spanId))
        assertThat(read.attributes.get(stringKey("fanbelt.tenant")), equalTo("acme"))
        assertThat(read.attributes.get(stringKey("fanbelt.state")), equalTo("count"))
    }

    @Test
    fun `a rule read records the access it found`() {
        tracing.inRequest {
            acme.read(Notes.pinboard, ActorKey("sam", Unit))
            acme.read(Notes.pinboard, ActorKey("ann", Unit))
        }

        assertThat(
            tracing.finished.filter { it.name == "read pinboard" }.map { it.attributes.get(stringKey("fanbelt.access")) },
            equalTo(listOf("allowed", "denied"))
        )
    }

    @Test
    fun `reading several states together is one span`() {
        tracing.inRequest { acme.reading { ctx -> ctx.read(Notes.count) + ctx.read(Notes.count) } }

        assertThat(tracing.finished.map { it.name }, equalTo(listOf("read", "request")))
    }
}
