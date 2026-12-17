/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.storyboard.showcase

import io.opentelemetry.api.OpenTelemetry
import io.opentelemetry.api.trace.SpanKind
import org.http4k.core.ContentType
import org.http4k.core.HttpHandler
import org.http4k.core.Method.GET
import org.http4k.core.Method.POST
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.OK
import org.http4k.core.body.form
import org.http4k.core.then
import org.http4k.filter.ClientFilters
import org.http4k.filter.OpenTelemetryTracing
import org.http4k.filter.ServerFilters
import org.http4k.routing.bind
import org.http4k.routing.path
import org.http4k.routing.routes

internal data class Drink(val id: String, val name: String, val description: String, val price: String)

private val drinks = listOf(
    Drink("flat-white", "Flat White", "Double ristretto, silky milk", "£3.40"),
    Drink("cortado", "Cortado", "Equal parts espresso and milk", "£3.10"),
    Drink("filter", "Batch Filter", "Washed Ethiopian, bright and floral", "£2.80"),
    Drink("mocha", "Mocha", "Espresso, cocoa and steamed milk", "£3.80")
)

internal fun coffeeShop(otel: OpenTelemetry): HttpHandler {
    lateinit var app: HttpHandler
    val api: HttpHandler = ClientFilters.OpenTelemetryTracing(otel).then { app(it) }

    fun query(operation: String, statement: String) =
        otel.getTracer("db")
            .spanBuilder(operation)
            .setSpanKind(SpanKind.CLIENT)
            .startSpan()
            .apply {
                setAttribute("db.system", "postgresql")
                setAttribute("db.operation", operation)
                setAttribute("db.statement", statement)
                end()
            }

    val routes = routes(
        "/api/drinks" bind GET to {
            query("SELECT", "SELECT id, name, description, price FROM drinks WHERE available ORDER BY name")
            Response(OK).body(drinks.joinToString("\n") { it.id })
        },
        "/api/orders" bind POST to { req ->
            query("INSERT", "INSERT INTO orders (drink_id, customer) VALUES ('${req.form("drink")}', '${req.form("name")}')")
            Response(OK).body("A-042")
        },
        "/" bind GET to {
            val available = api(Request(GET, "http://localhost/api/drinks")).bodyString().lines()
            page("Menu", menu(drinks.filter { it.id in available }))
        },
        "/order/{drink}" bind GET to { req ->
            page("Order", orderForm(drinks.first { it.id == req.path("drink") }))
        },
        "/order" bind POST to { req ->
            val drink = drinks.first { it.id == req.form("drink") }
            val name = req.form("name").orEmpty()
            val ticket = api(
                Request(POST, "http://localhost/api/orders").form("drink", drink.id).form("name", name)
            ).bodyString()
            page("Confirmed", confirmation(drink, name, ticket))
        }
    )
    app = ServerFilters.OpenTelemetryTracing(otel).then(routes)
    return app
}

private fun page(title: String, body: String) = Response(OK)
    .header("Content-Type", ContentType.TEXT_HTML.value)
    .body(
        """<!DOCTYPE html>
        |<html><head><meta charset="utf-8"><title>$title · Bean &amp; Byte</title>
        |<style>$styles</style></head>
        |<body><header><span class="logo">Bean &amp; Byte</span><span class="tag">Roasted in Shoreditch</span></header>
        |<main>$body</main></body></html>""".trimMargin()
    )

private fun menu(drinks: List<Drink>) =
    """<h1>Today's menu</h1><p class="lede">Order ahead and skip the queue.</p>
    |<div class="grid">${drinks.joinToString("") { card(it) }}</div>""".trimMargin()

private fun card(drink: Drink) =
    """<article class="card"><div class="cup"></div><h2>${drink.name}</h2><p>${drink.description}</p>
    |<div class="row"><span class="price">${drink.price}</span>
    |<a class="button" id="order-${drink.id}" href="/order/${drink.id}">Order</a></div></article>""".trimMargin()

private fun orderForm(drink: Drink) =
    """<h1>${drink.name}</h1><p class="lede">${drink.description} · ${drink.price}</p>
    |<form class="panel" method="post" action="/order">
    |<input type="hidden" name="drink" value="${drink.id}">
    |<label for="name">Name for the cup</label><input id="name" name="name" placeholder="Your name">
    |<button id="place-order" type="submit">Place order</button></form>""".trimMargin()

private fun confirmation(drink: Drink, name: String, ticket: String) =
    """<div class="panel done"><div class="tick">&#10003;</div><h1>Thanks, $name!</h1>
    |<p class="lede">Your ${drink.name} is on the bar. Ticket <strong>$ticket</strong>, ready in about 4 minutes.</p></div>""".trimMargin()

private val styles = """
    * { box-sizing: border-box; }
    body { margin: 0; font-family: -apple-system, 'Segoe UI', Helvetica, Arial, sans-serif; background: #faf6f1; color: #2b1d14; }
    header { display: flex; align-items: baseline; gap: 16px; padding: 22px 48px; background: #2b1d14; color: #f6e7d6; }
    .logo { font-size: 24px; font-weight: 800; letter-spacing: -0.02em; }
    .tag { font-size: 14px; opacity: .7; }
    main { padding: 40px 48px; max-width: 1100px; }
    h1 { font-size: 40px; margin: 0 0 8px; letter-spacing: -0.02em; }
    .lede { font-size: 18px; color: #7a5a44; margin: 0 0 32px; }
    .grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 20px; }
    .card { background: #fff; border-radius: 16px; padding: 22px; box-shadow: 0 6px 20px rgba(43,29,20,.08); }
    .card h2 { font-size: 20px; margin: 14px 0 6px; }
    .card p { font-size: 14px; color: #7a5a44; min-height: 40px; margin: 0 0 16px; }
    .cup { width: 44px; height: 44px; border-radius: 50%; background: radial-gradient(circle at 35% 35%, #e8c9a6, #a0673f 60%, #5c3a22); }
    .row { display: flex; justify-content: space-between; align-items: center; }
    .price { font-weight: 700; font-size: 18px; }
    .button, button { background: #c8763a; color: #fff; border: 0; border-radius: 999px; padding: 9px 18px; font-weight: 600; text-decoration: none; font-size: 15px; }
    .panel { background: #fff; border-radius: 16px; padding: 32px; max-width: 520px; box-shadow: 0 6px 20px rgba(43,29,20,.08); display: flex; flex-direction: column; gap: 12px; }
    label { font-weight: 600; }
    input { font-size: 18px; padding: 12px 14px; border: 1px solid #e2d3c3; border-radius: 10px; }
    .done { align-items: flex-start; }
    .tick { width: 56px; height: 56px; border-radius: 50%; background: #3f8f5b; color: #fff; font-size: 30px; display: flex; align-items: center; justify-content: center; }
""".trimIndent()
