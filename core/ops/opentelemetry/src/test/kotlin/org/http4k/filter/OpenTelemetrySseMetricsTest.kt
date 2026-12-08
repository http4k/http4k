package org.http4k.filter

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import io.opentelemetry.api.common.AttributeKey.stringKey
import io.opentelemetry.api.common.Attributes
import io.opentelemetry.sdk.metrics.SdkMeterProvider
import io.opentelemetry.sdk.testing.exporter.InMemoryMetricReader
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.routing.sse
import org.http4k.routing.sse.bind
import org.http4k.sse.SseResponse
import org.http4k.sse.then
import org.http4k.util.TickingClock
import org.junit.jupiter.api.Test
import java.time.Duration

class OpenTelemetrySseMetricsTest {

    private val reader = InMemoryMetricReader.create()
    private val meter = SdkMeterProvider.builder().registerMetricReader(reader).build().get("test")
    private val clock = TickingClock()

    private val stream = Attributes.of(
        stringKey("path"), "teams_team",
        stringKey("method"), "GET",
        stringKey("status"), "200",
    )

    @Test
    fun `a stream is counted when it connects`() {
        val app = ServerFilters.OpenTelemetrySseMetrics.RequestCounter(meter, clock = clock)
            .then(sse("/teams/{team}" bind { SseResponse { } }))

        app(Request(GET, "/teams/globex")).consumer(OpenStream())

        assertThat(reader.counted("http.server.request.count", stream), equalTo(1L))
    }

    @Test
    fun `a stream is timed from connect to close`() {
        val app = ServerFilters.OpenTelemetrySseMetrics.RequestTimer(meter, clock = clock)
            .then(sse("/teams/{team}" bind { SseResponse { } }))
        val client = OpenStream()
        app(Request(GET, "/teams/globex")).consumer(client)

        assertThat(reader.timed("http.server.request.latency", stream), equalTo(emptyList()))

        clock.tick(Duration.ofMinutes(1))
        client.close()

        assertThat(reader.timed("http.server.request.latency", stream), equalTo(listOf(62000.0)))
    }
}

fun InMemoryMetricReader.counted(name: String, attributes: Attributes) = collectAllMetrics()
    .filter { it.name == name }
    .flatMap { it.longSumData.points }
    .filter { it.attributes == attributes }
    .sumOf { it.value }

fun InMemoryMetricReader.timed(name: String, attributes: Attributes) = collectAllMetrics()
    .filter { it.name == name && it.unit == "ms" }
    .flatMap { it.histogramData.points }
    .filter { it.attributes == attributes && it.count > 0 }
    .map { it.sum }
