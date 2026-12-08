package org.http4k.fanbelt.page

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import io.opentelemetry.api.common.AttributeKey.stringKey
import io.opentelemetry.sdk.OpenTelemetrySdk
import io.opentelemetry.sdk.metrics.SdkMeterProvider
import io.opentelemetry.sdk.testing.exporter.InMemoryMetricReader
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.fanbelt.acme
import org.http4k.fanbelt.bus.Topic
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.state.DerivedState
import org.http4k.fanbelt.testing.infrastructure.TestScheduler
import org.http4k.template.ViewModel
import org.junit.jupiter.api.Test

class RedrawMetricsTest {
    private data class Shown(val value: String) : ViewModel

    private val metrics = InMemoryMetricReader.create()
    private val scheduler = TestScheduler()
    private val infra = AppInfra(
        AppRuntime(
            clock = scheduler.clock,
            scheduler = scheduler,
            events = {},
            openTelemetry = OpenTelemetrySdk.builder().setMeterProvider(SdkMeterProvider.builder().registerMetricReader(metrics).build()).build(),
        )
    ).apply { start() }
    private val scope = infra.scope(acme)

    @Test
    fun `each redraw is timed, by region and by whether it changed, didn't change or failed`() {
        var value: String? = "1"
        val region = Region("count", { """<p id="count">${(it as Shown).value}</p>""" }, DerivedState("count") { ctx, _: Unit ->
            ctx.watch(Topic.of("t"))
            value ?: error("database down")
        }) { shown -> Shown(shown) }
        region.watch(scope, Request(GET, "/"), Unit) {}
        scheduler.runUntilIdle()

        redrawWith { }
        redrawWith { value = "2" }
        redrawWith { value = null }

        assertThat(redraws(), equalTo(mapOf("changed" to 2L, "unchanged" to 1L, "failed" to 1L)))
    }

    private fun redrawWith(change: () -> Unit) {
        change()
        scope.bus.publish(Topic.of("t"))
        scheduler.runUntilIdle()
    }

    private fun redraws() = metrics.collectAllMetrics()
        .filter { it.name == "fanbelt.redraw.duration" && it.unit == "s" }
        .flatMap { it.histogramData.points }
        .filter { it.attributes.get(stringKey("fanbelt.region")) == "count" }
        .associate { it.attributes.get(stringKey("fanbelt.redraw")) to it.count }
}
