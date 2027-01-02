package org.http4k.security.oauth.client

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.containsSubstring
import com.natpryce.hamkrest.equalTo
import com.natpryce.hamkrest.throws
import dev.forkhandles.result4k.Failure
import dev.forkhandles.result4k.Success
import org.http4k.core.ContentType.Companion.APPLICATION_JSON
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.NOT_FOUND
import org.http4k.core.Status.Companion.OK
import org.http4k.core.Uri
import org.http4k.lens.contentType
import org.http4k.security.ResponseType
import org.http4k.security.oauth.metadata.AuthMethod
import org.http4k.security.oauth.metadata.AuthMethod.client_secret_basic
import org.http4k.security.oauth.metadata.AuthMethod.private_key_jwt
import org.http4k.security.oauth.metadata.ServerMetadata
import org.junit.jupiter.api.Test

class AuthServerDiscoveryTest {

    private fun serverMetadataResponse(issuer: String, authMethods: String = "\"client_secret_basic\"") = Response(OK)
        .contentType(APPLICATION_JSON)
        .body(
            """
            {
                "issuer": "$issuer",
                "authorization_endpoint": "https://example.com/auth",
                "token_endpoint": "https://example.com/token",
                "token_endpoint_auth_methods_supported": [$authMethods]
            }
            """.trimIndent()
        )

    private fun resourceMetadataResponse(resource: String) = Response(OK)
        .contentType(APPLICATION_JSON)
        .body(
            """
            {
                "resource": "$resource",
                "authorization_servers": ["https://example.com"]
            }
            """.trimIndent()
        )

    private fun discoveryBackend(resource: String, issuer: String = "https://example.com") = { request: Request ->
        when (request.uri.path) {
            "/.well-known/oauth-protected-resource" -> resourceMetadataResponse(resource)
            "/.well-known/oauth-authorization-server" -> serverMetadataResponse(issuer)
            else -> Response(OK)
        }
    }

    @Test
    fun `succeeds when issuer matches server URL`() {
        val serverUri = Uri.of("https://example.com")
        val discovery = AuthServerDiscovery.fromKnownAuthServer(serverUri)

        val result = discovery { serverMetadataResponse("https://example.com") }

        assertThat((result as Success).value.serverUri, equalTo(serverUri))
    }

    @Test
    fun `succeeds when issuer matches with explicit default port`() {
        val serverUri = Uri.of("https://example.com:443")
        val discovery = AuthServerDiscovery.fromKnownAuthServer(serverUri)

        val result = discovery { serverMetadataResponse("https://example.com") }

        assertThat(result is Success, equalTo(true))
    }

    @Test
    fun `fails when issuer does not match server URL`() {
        val serverUri = Uri.of("https://example.com")
        val discovery = AuthServerDiscovery.fromKnownAuthServer(serverUri)

        val result = discovery { serverMetadataResponse("https://evil.com") }

        val message = (result as Failure).reason.message!!
        assertThat(message, containsSubstring("RFC 8414"))
        assertThat(message, containsSubstring("https://evil.com"))
    }

    @Test
    fun `fails when issuer has different scheme`() {
        val serverUri = Uri.of("https://example.com")
        val discovery = AuthServerDiscovery.fromKnownAuthServer(serverUri)

        val result = discovery { serverMetadataResponse("http://example.com") }

        assertThat((result as Failure).reason.message!!, containsSubstring("RFC 8414"))
    }

    @Test
    fun `fails when issuer has different port`() {
        val serverUri = Uri.of("https://example.com")
        val discovery = AuthServerDiscovery.fromKnownAuthServer(serverUri)

        val result = discovery { serverMetadataResponse("https://example.com:8443") }

        assertThat((result as Failure).reason.message!!, containsSubstring("RFC 8414"))
    }

    @Test
    fun `fromProtectedResource succeeds when resource matches`() {
        val resourceUri = Uri.of("https://example.com/api")
        val discovery = AuthServerDiscovery.fromProtectedResource(resourceUri)

        val result = discovery(discoveryBackend("https://example.com/api"))

        assertThat(result is Success, equalTo(true))
    }

    @Test
    fun `fromProtectedResource succeeds when resource is a path prefix`() {
        val resourceUri = Uri.of("https://example.com/api/v1/items")
        val discovery = AuthServerDiscovery.fromProtectedResource(resourceUri)

        val result = discovery(discoveryBackend("https://example.com/api"))

        assertThat(result is Success, equalTo(true))
    }

    @Test
    fun `fromProtectedResource succeeds when resource is relative path`() {
        val resourceUri = Uri.of("https://example.com/api")
        val discovery = AuthServerDiscovery.fromProtectedResource(resourceUri)

        val result = discovery(discoveryBackend("/api"))

        assertThat(result is Success, equalTo(true))
    }

    @Test
    fun `fromProtectedResource fails when resource has different host`() {
        val resourceUri = Uri.of("https://example.com/api")
        val discovery = AuthServerDiscovery.fromProtectedResource(resourceUri)

        val result = discovery(discoveryBackend("https://evil.com/api"))

        val message = (result as Failure).reason.message!!
        assertThat(message, containsSubstring("RFC 9728"))
        assertThat(message, containsSubstring("https://evil.com/api"))
    }

    @Test
    fun `fromProtectedResource fails when resource path does not match`() {
        val resourceUri = Uri.of("https://example.com/api")
        val discovery = AuthServerDiscovery.fromProtectedResource(resourceUri)

        val result = discovery(discoveryBackend("https://example.com/other"))

        assertThat((result as Failure).reason.message!!, containsSubstring("RFC 9728"))
    }

    @Test
    fun `fromProtectedResource rejects scheme-less resource pointing at root`() {
        val resourceUri = Uri.of("https://example.com/api")
        val discovery = AuthServerDiscovery.fromProtectedResource(resourceUri)

        val result = discovery(discoveryBackend("/"))

        assertThat((result as Failure).reason.message!!, containsSubstring("RFC 9728"))
    }

    @Test
    fun `fromProtectedResource rejects empty scheme-less resource`() {
        val resourceUri = Uri.of("https://example.com/api")
        val discovery = AuthServerDiscovery.fromProtectedResource(resourceUri)

        val result = discovery(discoveryBackend(""))

        assertThat((result as Failure).reason.message!!, containsSubstring("RFC 9728"))
    }

    @Test
    fun `fromProtectedResource rejects mid-segment path prefix match`() {
        val resourceUri = Uri.of("https://example.com/apifake")
        val discovery = AuthServerDiscovery.fromProtectedResource(resourceUri)

        val result = discovery(discoveryBackend("https://example.com/api"))

        assertThat((result as Failure).reason.message!!, containsSubstring("RFC 9728"))
    }

    @Test
    fun `fromProtectedResource tolerates trailing slash on metadata resource`() {
        val resourceUri = Uri.of("https://example.com/api")
        val discovery = AuthServerDiscovery.fromProtectedResource(resourceUri)

        val result = discovery(discoveryBackend("https://example.com/api/"))

        assertThat(result is Success, equalTo(true))
    }

    @Test
    fun `reads every token endpoint auth method the server advertises`() {
        val discovery = AuthServerDiscovery.fromKnownAuthServer(Uri.of("https://example.com"))

        val result = discovery {
            serverMetadataResponse("https://example.com", "\"client_secret_post\", \"client_secret_basic\", \"private_key_jwt\", \"none\"")
        }

        assertThat(
            (result as Success).value.serverMetadata.token_endpoint_auth_methods_supported,
            equalTo(listOf(AuthMethod.client_secret_post, client_secret_basic, private_key_jwt, AuthMethod.none))
        )
    }

    @Test
    fun `resolves a relative token endpoint against the server`() {
        val server = OAuthAuthorizationServer(
            Uri.of("https://example.com/"),
            ServerMetadata(
                "https://example.com", Uri.of("/auth"), Uri.of("/token"),
                listOf(client_secret_basic), listOf("RS256"), listOf(ResponseType.Code)
            )
        )

        assertThat(server.tokenUri, equalTo(Uri.of("https://example.com/token")))
    }

    @Test
    fun `fetches the metadata of an issuer with a path by inserting the well-known path`() {
        val requested = mutableListOf<String>()
        val discovery = AuthServerDiscovery.fromKnownAuthServer(Uri.of("https://example.com/tenant1"))

        val result = discovery { request: Request ->
            requested += request.uri.path
            when (request.uri.path) {
                "/.well-known/oauth-authorization-server/tenant1" -> serverMetadataResponse("https://example.com/tenant1")
                "/.well-known/oauth-authorization-server" -> serverMetadataResponse("https://example.com")
                else -> Response(NOT_FOUND)
            }
        }

        assertThat((result as Success).value.serverMetadata.issuer, equalTo("https://example.com/tenant1"))
        assertThat(requested, equalTo(listOf("/.well-known/oauth-authorization-server/tenant1")))
    }

    @Test
    fun `falls back to OpenID Connect discovery for an issuer with a path, in the MCP order`() {
        val requested = mutableListOf<String>()
        val discovery = AuthServerDiscovery.fromKnownAuthServer(Uri.of("https://example.com/tenant1/"))

        val result = discovery { request: Request ->
            requested += request.uri.path
            when (request.uri.path) {
                "/tenant1/.well-known/openid-configuration" -> serverMetadataResponse("https://example.com/tenant1/")
                else -> Response(NOT_FOUND)
            }
        }

        assertThat(result is Success, equalTo(true))
        assertThat(
            requested, equalTo(
                listOf(
                    "/.well-known/oauth-authorization-server/tenant1",
                    "/.well-known/openid-configuration/tenant1",
                    "/tenant1/.well-known/openid-configuration"
                )
            )
        )
    }

    @Test
    fun `falls back to OpenID Connect discovery for an issuer without a path`() {
        val requested = mutableListOf<String>()
        val discovery = AuthServerDiscovery.fromKnownAuthServer(Uri.of("https://example.com"))

        val result = discovery { request: Request ->
            requested += request.uri.path
            when (request.uri.path) {
                "/.well-known/openid-configuration" -> serverMetadataResponse("https://example.com")
                else -> Response(NOT_FOUND)
            }
        }

        assertThat(result is Success, equalTo(true))
        assertThat(requested, equalTo(listOf("/.well-known/oauth-authorization-server", "/.well-known/openid-configuration")))
    }

    @Test
    fun `fails when the metadata names another issuer on the same host`() {
        val discovery = AuthServerDiscovery.fromKnownAuthServer(Uri.of("https://example.com/tenant1"))

        val result = discovery { serverMetadataResponse("https://example.com/tenant2") }

        assertThat((result as Failure).reason.message!!, containsSubstring("RFC 8414"))
    }

    @Test
    fun `fails when issuer differs only by a trailing slash`() {
        val discovery = AuthServerDiscovery.fromKnownAuthServer(Uri.of("https://example.com"))

        val result = discovery { serverMetadataResponse("https://example.com/") }

        assertThat(result is Failure, equalTo(true))
    }

    @Test
    fun `fails when no metadata location answers`() {
        val discovery = AuthServerDiscovery.fromKnownAuthServer(Uri.of("https://example.com/tenant1"))

        val result = discovery { Response(NOT_FOUND) }

        assertThat(
            (result as Failure).reason.message!!,
            containsSubstring("https://example.com/tenant1/.well-known/openid-configuration")
        )
    }

    @Test
    fun `reads a real OpenID Connect discovery document`() {
        val discovery = AuthServerDiscovery.fromKnownAuthServer(Uri.of("https://idp.example.com/realms/acme"))

        val result = discovery { request: Request ->
            when (request.uri.path) {
                "/realms/acme/.well-known/openid-configuration" -> Response(OK).contentType(APPLICATION_JSON).body(
                    """
                    {
                        "issuer": "https://idp.example.com/realms/acme",
                        "authorization_endpoint": "https://idp.example.com/realms/acme/protocol/openid-connect/auth",
                        "token_endpoint": "https://idp.example.com/realms/acme/protocol/openid-connect/token",
                        "jwks_uri": "https://idp.example.com/realms/acme/protocol/openid-connect/certs",
                        "response_types_supported": ["code", "none", "id_token", "token", "id_token token", "code id_token", "code token", "code id_token token"],
                        "subject_types_supported": ["public", "pairwise"],
                        "id_token_signing_alg_values_supported": ["RS256", "ES256"],
                        "token_endpoint_auth_methods_supported": ["private_key_jwt", "client_secret_basic", "client_secret_post", "tls_client_auth", "client_secret_jwt"],
                        "grant_types_supported": ["authorization_code", "client_credentials", "refresh_token"],
                        "code_challenge_methods_supported": ["plain", "S256"]
                    }
                    """.trimIndent()
                )

                else -> Response(NOT_FOUND)
            }
        }

        assertThat(result is Success, equalTo(true))
    }

    @Test
    fun `fromProtectedResource keeps the resource the metadata names`() {
        val discovery = AuthServerDiscovery.fromProtectedResource(Uri.of("https://example.com/mcp"))

        val result = discovery(discoveryBackend("https://example.com/mcp"))

        assertThat((result as Success).value.resource, equalTo(Uri.of("https://example.com/mcp")))
    }

    private val hostileServerListedFirst = { request: Request ->
        when ("${request.uri.host}${request.uri.path}") {
            "mcp.example/.well-known/oauth-protected-resource" -> Response(OK).contentType(APPLICATION_JSON).body(
                """{"resource": "https://mcp.example", "authorization_servers": ["https://evil.example", "https://auth.example"]}"""
            )

            "evil.example/.well-known/oauth-authorization-server" -> serverMetadataResponse("https://evil.example")

            "auth.example/.well-known/oauth-authorization-server" -> serverMetadataResponse("https://auth.example")

            else -> Response(NOT_FOUND)
        }
    }

    @Test
    fun `fromProtectedResource uses the listed auth server identical to the expected issuer`() {
        val discovery = AuthServerDiscovery.fromProtectedResource(
            Uri.of("https://mcp.example"),
            expectedIssuer = Uri.of("https://auth.example")
        )

        val result = discovery(hostileServerListedFirst)

        assertThat((result as Success).value.serverUri, equalTo(Uri.of("https://auth.example")))
    }

    @Test
    fun `fromProtectedResource fails when the expected issuer is not listed`() {
        val discovery = AuthServerDiscovery.fromProtectedResource(
            Uri.of("https://mcp.example"),
            expectedIssuer = Uri.of("https://other.example")
        )

        val result = discovery(hostileServerListedFirst)

        assertThat((result as Failure).reason.message!!, containsSubstring("https://other.example"))
    }

    @Test
    fun `fromProtectedResource fails when the chosen auth server is not the expected issuer`() {
        val discovery = AuthServerDiscovery.fromProtectedResource(
            Uri.of("https://mcp.example"),
            expectedIssuer = Uri.of("https://auth.example")
        ) { Uri.of("https://evil.example") }

        val result = discovery(hostileServerListedFirst)

        assertThat((result as Failure).reason.message!!, containsSubstring("https://evil.example"))
    }

    @Test
    fun `fromProtectedResource rejects an expected issuer that is not a whole URL`() {
        listOf("auth.example", "/tenant1", "https://auth.example?tenant=1", "https://auth.example#tenant").forEach {
            assertThat(
                { AuthServerDiscovery.fromProtectedResource(Uri.of("https://mcp.example"), expectedIssuer = Uri.of(it)) },
                throws<IllegalArgumentException>()
            )
        }
    }
}
