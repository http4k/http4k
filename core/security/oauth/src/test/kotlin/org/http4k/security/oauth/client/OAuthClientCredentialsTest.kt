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
import org.http4k.security.oauth.metadata.AuthMethod.client_secret_basic
import org.junit.jupiter.api.Test

class OAuthClientCredentialsTest {

    @Test
    fun `auths with correct form`() {
        val app = ClientFilters.OAuthClientCredentials(
            Credentials(user = "hello", password = "world"),
            scopes = listOf("someactivity.write")
        ).then { req: Request -> Response(Status.OK).body(req.bodyString()) }
        assertThat(
            app(Request(Method.POST, "")).bodyString(),
            equalTo("grant_type=client_credentials&client_id=hello&client_secret=world&scope=someactivity.write")
        )
    }

    @Test
    fun `omits scope if not provided`() {
        val app = ClientFilters.OAuthClientCredentials(
            Credentials("hello", "world"),
            scopes = emptyList()
        ).then { req: Request -> Response(Status.OK).body(req.bodyString()) }
        assertThat(
            app(Request(Method.POST, "")).bodyString(),
            equalTo("grant_type=client_credentials&client_id=hello&client_secret=world")
        )
    }

    @Test
    fun `sends the secret in a basic auth header`() {
        val app = ClientFilters.OAuthClientCredentials(
            Credentials("hello", "world"),
            scopes = listOf("someactivity.write"),
            authMethod = client_secret_basic
        ).then { req: Request -> Response(Status.OK).header("auth", req.header("Authorization")).body(req.bodyString()) }

        val response = app(Request(Method.POST, ""))

        assertThat(response.header("auth"), equalTo("Basic aGVsbG86d29ybGQ="))
        assertThat(response.bodyString(), equalTo("grant_type=client_credentials&scope=someactivity.write"))
    }
}
