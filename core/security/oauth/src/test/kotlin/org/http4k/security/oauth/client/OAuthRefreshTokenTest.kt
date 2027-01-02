package org.http4k.security.oauth.client

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.core.Credentials
import org.http4k.core.Method
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status
import org.http4k.core.then
import org.http4k.filter.ClientFilters
import org.http4k.security.oauth.core.RefreshToken
import org.http4k.security.oauth.metadata.AuthMethod.client_secret_basic
import org.junit.jupiter.api.Test

class OAuthRefreshTokenTest {

    @Test
    fun `auths with correct form`() {
        val app = ClientFilters.OAuthRefreshToken(
            Credentials("hello", "world"),
            RefreshToken("goodbye"),
            scopes = listOf("someactivity.read", "someactivity.write")
        ).then { req: Request -> Response(Status.OK).body(req.bodyString()) }
        assertThat(
            app(Request(Method.POST, "")).bodyString(),
            equalTo(
                "grant_type=refresh_token" +
                    "&client_id=hello" +
                    "&client_secret=world" +
                    "&refresh_token=goodbye" +
                    "&scope=someactivity.read+someactivity.write"
            )
        )
    }

    @Test
    fun `omits scope if not provided`() {
        val app = ClientFilters.OAuthRefreshToken(
            Credentials("hello", "world"),
            RefreshToken("goodbye"),
            scopes = emptyList()
        ).then { req: Request -> Response(Status.OK).body(req.bodyString()) }
        assertThat(
            app(Request(Method.POST, "")).bodyString(),
            equalTo(
                "grant_type=refresh_token" +
                    "&client_id=hello" +
                    "&client_secret=world" +
                    "&refresh_token=goodbye"
            )
        )
    }

    @Test
    fun `sends the secret in a basic auth header`() {
        val app = ClientFilters.OAuthRefreshToken(
            Credentials("hello", "world"),
            RefreshToken("goodbye"),
            authMethod = client_secret_basic
        ).then { req: Request -> Response(Status.OK).header("auth", req.header("Authorization")).body(req.bodyString()) }

        val response = app(Request(Method.POST, ""))

        assertThat(response.header("auth"), equalTo("Basic aGVsbG86d29ybGQ="))
        assertThat(response.bodyString(), equalTo("grant_type=refresh_token&refresh_token=goodbye"))
    }
}
