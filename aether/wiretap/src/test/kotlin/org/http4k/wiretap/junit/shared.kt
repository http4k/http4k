/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
import io.opentelemetry.api.GlobalOpenTelemetry
import io.opentelemetry.api.OpenTelemetry
import io.opentelemetry.api.baggage.Baggage
import io.opentelemetry.api.trace.Span
import org.http4k.core.HttpHandler
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status
import org.http4k.core.then
import org.http4k.events.AutoMarshallingEvents
import org.http4k.events.AutoOpenTelemetryEvents
import org.http4k.events.Event
import org.http4k.filter.ClientFilters
import org.http4k.filter.OpenTelemetryTracing
import org.http4k.filter.ServerFilters
import org.http4k.format.Moshi
import org.http4k.routing.RoutingHttpHandler
import org.http4k.routing.bind
import org.http4k.routing.routes

fun App(
    httpClient: HttpHandler = { _: Request -> Response(Status.OK) },
    name: String = "test app",
    oTel: OpenTelemetry = GlobalOpenTelemetry.get()
): RoutingHttpHandler {
    val tracer = oTel.tracerProvider.get(name)
    val tracedClient = ClientFilters.OpenTelemetryTracing(oTel)
        .then(httpClient)
    val logger = oTel.logsBridge.get(name)
    val events: (Event) -> Unit = { event ->
        AutoOpenTelemetryEvents(Moshi, oTel)(event)
        AutoMarshallingEvents(Moshi)(event)
    }
    return ServerFilters.OpenTelemetryTracing(oTel)
        .then(routes("/{path:.*}" bind GET to { req ->
            Baggage.current().toBuilder()
                .put("user.id", "user-42")
                .put("session.id", "sess-abc123")
                .build()
                .makeCurrent().use {
                    Span.current().setAttribute("app.request.id", "test-123")

                    val validateSpan = tracer.spanBuilder("validate-request").startSpan()
                    validateSpan.makeCurrent().use {
                        validateSpan.setAttribute("validation.result", "passed")
                        validateSpan.addEvent("request-validated")
                    }
                    validateSpan.end()

                    logger.logRecordBuilder()
                        .setBody("handling request")
                        .setAttribute(io.opentelemetry.api.common.AttributeKey.stringKey("log.level"), "INFO")
                        .emit()
                    events(RequestProcessed(req.uri.path, "user-42"))
                    println("downstream warning: slow response detected")

                    val fetchSpan = tracer.spanBuilder("fetch-downstream").startSpan()
                    val result = fetchSpan.makeCurrent().use {
                        tracedClient(
                            Request(GET, "http://c2/downstream1")
                                .header("Accept", "application/json")
                                .header("X-Correlation-Id", "corr-001")
                        )
                        tracedClient(
                            Request(GET, "http://c3/downstream2")
                                .header("Accept", "application/json")
                                .header("X-Correlation-Id", "corr-001")
                        )
                    }
                    fetchSpan.end()
                    result
                }
        }))
}

fun testRequest() = Request(GET, "/")
    .header("Accept", "application/json")
    .header("Authorization", "Bearer test-token")
    .header("X-Request-Id", "req-abc-123")
    .header("User-Agent", "http4k-test/1.0")
    .query("page", "1")
    .query("limit", "25")
    .query("sort", "created_at")

data class RequestProcessed(val path: String, val userId: String) : Event
