package org.http4k.security

import com.natpryce.hamkrest.absent
import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.core.Credentials
import org.http4k.core.Method.POST
import org.http4k.core.Request
import org.http4k.core.Uri
import org.http4k.security.oauth.client.OAuthAuthorizationServer
import org.http4k.security.oauth.metadata.AuthMethod
import org.http4k.security.oauth.metadata.AuthMethod.client_secret_basic
import org.http4k.security.oauth.metadata.AuthMethod.client_secret_post
import org.http4k.security.oauth.metadata.AuthMethod.private_key_jwt
import org.http4k.security.oauth.metadata.ServerMetadata
import org.junit.jupiter.api.Test

class ClientAuthenticationTest {

    private val credentials = Credentials("hello", "world")
    private val tokenRequest = Request(POST, "/token").body("grant_type=client_credentials")

    @Test
    fun `client_secret_post puts the client id and secret in the form`() {
        assertThat(
            ClientSecretPost(credentials).authenticate(tokenRequest).bodyString(),
            equalTo("grant_type=client_credentials&client_id=hello&client_secret=world")
        )
    }

    @Test
    fun `client_secret_post does not repeat a client id already in the form`() {
        val request = Request(POST, "/token").body("grant_type=authorization_code&client_id=hello&code=abc")

        assertThat(
            ClientSecretPost(credentials).authenticate(request).bodyString(),
            equalTo("grant_type=authorization_code&client_id=hello&code=abc&client_secret=world")
        )
    }

    @Test
    fun `client_secret_basic sends the client id and secret in an Authorization header`() {
        val authenticated = ClientSecretBasic(credentials).authenticate(tokenRequest)

        assertThat(authenticated.header("Authorization"), equalTo("Basic aGVsbG86d29ybGQ="))
        assertThat(authenticated.bodyString(), equalTo("grant_type=client_credentials"))
    }

    @Test
    fun `an auth server that advertises client_secret_basic gets the secret in a header`() {
        val authenticated = serverSupporting(private_key_jwt, client_secret_basic)
            .clientSecretAuthentication(credentials)
            .authenticate(tokenRequest)

        assertThat(authenticated.header("Authorization"), equalTo("Basic aGVsbG86d29ybGQ="))
    }

    @Test
    fun `an auth server that lists no methods gets the secret in a header, the RFC 8414 default`() {
        val authenticated = serverSupporting().clientSecretAuthentication(credentials).authenticate(tokenRequest)

        assertThat(authenticated.header("Authorization"), equalTo("Basic aGVsbG86d29ybGQ="))
    }

    @Test
    fun `an auth server that lists methods without client_secret_basic gets the secret in the form`() {
        val authenticated = serverSupporting(client_secret_post).clientSecretAuthentication(credentials)
            .authenticate(tokenRequest)

        assertThat(authenticated.header("Authorization"), absent())
        assertThat(authenticated.bodyString(), equalTo("grant_type=client_credentials&client_id=hello&client_secret=world"))
    }

    private fun serverSupporting(vararg methods: AuthMethod) = OAuthAuthorizationServer(
        Uri.of("https://auth.example"),
        ServerMetadata(
            issuer = "https://auth.example",
            authorization_endpoint = Uri.of("/authorize"),
            token_endpoint = Uri.of("/token"),
            token_endpoint_auth_methods_supported = methods.toList(),
            token_endpoint_auth_signing_alg_values_supported = emptyList(),
            response_types_supported = emptyList(),
        )
    )
}
