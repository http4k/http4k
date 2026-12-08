package org.http4k.filter

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import io.opentelemetry.api.common.AttributeKey.stringKey
import io.opentelemetry.api.common.Attributes
import io.opentelemetry.sdk.metrics.SdkMeterProvider
import io.opentelemetry.sdk.testing.exporter.InMemoryMetricReader
import org.http4k.core.Method.GET
import org.http4k.core.PolyFilter
import org.http4k.core.PolyHandler
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.OK
import org.http4k.core.then
import org.http4k.routing.bind
import org.http4k.routing.routes
import org.http4k.routing.sse
import org.http4k.sse.SseResponse
import org.http4k.util.TickingClock
import org.junit.jupiter.api.Test
import org.http4k.routing.sse.bind as sseBind

class OpenTelemetryPolyMetricsTest {

    private val reader = InMemoryMetricReader.create()
    private val meter = SdkMeterProvider.builder().registerMetricReader(reader).build().get("test")
    private val clock = TickingClock()

    private val request = Attributes.of(stringKey("path"), "teams", stringKey("method"), "GET", stringKey("status"), "200")
    private val stream = Attributes.of(stringKey("path"), "teams_team", stringKey("method"), "GET", stringKey("status"), "200")

    @Test
    fun `requests and streams are both counted`() {
        val app = PolyFilters.OpenTelemetryMetrics.RequestCounter(meter, clock = clock).serving()

        app.http!!(Request(GET, "/teams"))
        app.sse!!(Request(GET, "/teams/globex")).consumer(OpenStream())

        assertThat(reader.counted("http.server.request.count", request), equalTo(1L))
        assertThat(reader.counted("http.server.request.count", stream), equalTo(1L))
    }

    @Test
    fun `requests and streams are both timed`() {
        val app = PolyFilters.OpenTelemetryMetrics.RequestTimer(meter, clock = clock).serving()

        app.http!!(Request(GET, "/teams"))
        val client = OpenStream()
        app.sse!!(Request(GET, "/teams/globex")).consumer(client)
        client.close()

        assertThat(reader.timed("http.server.request.latency", request), equalTo(listOf(1000.0)))
        assertThat(reader.timed("http.server.request.latency", stream), equalTo(listOf(2000.0)))
    }

    private fun PolyFilter.serving() = then(
        PolyHandler(
            http = routes("/teams" bind GET to { Response(OK) }),
            sse = sse("/teams/{team}" sseBind { SseResponse { } }),
        )
    )
}
