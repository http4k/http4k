package org.http4k.security

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.core.Credentials
import org.http4k.core.Filter
import org.http4k.core.HttpHandler
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.OK
import org.http4k.core.Status.Companion.UNAUTHORIZED
import org.http4k.hamkrest.hasBody
import org.http4k.hamkrest.hasStatus
import org.http4k.lens.Query
import org.http4k.lens.RequestKey
import org.junit.jupiter.api.Test
import java.util.concurrent.atomic.AtomicInteger

class OrSecurityTest {

    private val callCount = AtomicInteger(0)

    private val next: HttpHandler = {
        callCount.incrementAndGet()
        Response(OK)
    }

    private val composite = ApiKeySecurity(Query.required("first"), { true })
        .or(ApiKeySecurity(Query.required("second"), { true }))
        .or(ApiKeySecurity(Query.required("third"), { true }))

    @Test
    fun `toString makes sense`() {
        assertThat(FooBar.or(BarFoo).or(FooBar).toString(), equalTo("OrSecurity(all=[FooBar, BarFoo, FooBar])"))
    }

    @Test
    fun `requires either securities to pass to succeed`() {
        val handler = composite.filter(next)
        assertThat(handler(Request(GET, "")), hasStatus(UNAUTHORIZED))
        assertThat(handler(Request(GET, "?first=true")), hasStatus(OK))
        assertThat(callCount.get(), equalTo(1))
        assertThat(handler(Request(GET, "?second=true")), hasStatus(OK))
        assertThat(callCount.get(), equalTo(2))
        assertThat(handler(Request(GET, "?first=true&second=true")), hasStatus(OK))
        assertThat(callCount.get(), equalTo(3))
    }

    @Test
    fun `returns the response of the handler when a security passes and the handler responds with unauthorized`() {
        val handlerResponse = Response(UNAUTHORIZED).header("X-From-Handler", "true").body("from handler")
        val handler = composite.filter { handlerResponse }
        assertThat(handler(Request(GET, "?second=true")), equalTo(handlerResponse))
    }

    @Test
    fun `calls the handler once when several securities pass and the handler responds with unauthorized`() {
        val handler = composite.filter {
            callCount.incrementAndGet()
            Response(UNAUTHORIZED)
        }
        handler(Request(GET, "?first=true&second=true"))
        assertThat(callCount.get(), equalTo(1))
    }

    @Test
    fun `passes the request as modified by the passing security to the handler`() {
        val user = RequestKey.required<String>("user")
        val handler = ApiKeySecurity(Query.required("other"), { true })
            .or(ApiKeySecurity(Query.required("key"), user, { "user-$it" }))
            .filter { Response(OK).body(user(it)) }
        assertThat(handler(Request(GET, "?key=bob")), hasBody("user-bob"))
    }

    @Test
    fun `returns the response as modified by the passing security`() {
        val refreshing = object : Security {
            override val filter = Filter { next -> { next(it).header("X-Session", "refreshed") } }
        }
        val handler = ApiKeySecurity(Query.required("other"), { true }).or(refreshing).filter { Response(OK) }
        assertThat(handler(Request(GET, "")), equalTo(Response(OK).header("X-Session", "refreshed")))
    }

    @Test
    fun `returns the response of the first security when all securities fail`() {
        val handler = BasicAuthSecurity("first", Credentials("user", "password"))
            .or(BasicAuthSecurity("second", Credentials("user", "password")))
            .filter(next)
        assertThat(
            handler(Request(GET, "")),
            equalTo(Response(UNAUTHORIZED).header("WWW-Authenticate", "Basic Realm=\"first\""))
        )
    }
}
