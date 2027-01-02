/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.client

import com.natpryce.hamkrest.absent
import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.containsSubstring
import com.natpryce.hamkrest.equalTo
import dev.forkhandles.result4k.valueOrNull
import org.http4k.ai.mcp.stateless.ToolResponse.Ok
import org.http4k.ai.mcp.stateless.client.http.HttpMcpClient
import org.http4k.ai.mcp.stateless.model.Content
import org.http4k.ai.mcp.stateless.model.McpEntity
import org.http4k.ai.mcp.stateless.model.Tool
import org.http4k.ai.mcp.stateless.protocol.ServerMetaData
import org.http4k.ai.mcp.stateless.protocol.Version
import org.http4k.ai.mcp.stateless.server.security.OAuthMcpSecurity
import org.http4k.ai.model.ToolName
import org.http4k.client.JavaHttpClient
import org.http4k.core.BodyMode.Stream
import org.http4k.core.ContentType.Companion.APPLICATION_JSON
import org.http4k.core.Credentials
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.NOT_FOUND
import org.http4k.core.Status.Companion.OK
import org.http4k.core.Status.Companion.UNAUTHORIZED
import org.http4k.core.Uri
import org.http4k.core.body.form
import org.http4k.core.then
import org.http4k.filter.ClientFilters
import org.http4k.lens.contentType
import org.http4k.routing.bind
import org.http4k.routing.routes
import org.http4k.routing.stateless.bind
import org.http4k.routing.stateless.mcp
import org.http4k.security.ResponseType.Code
import org.http4k.security.oauth.format.OAuthMoshi
import org.http4k.security.oauth.metadata.AuthMethod
import org.http4k.security.oauth.metadata.AuthMethod.client_secret_basic
import org.http4k.security.oauth.metadata.AuthMethod.client_secret_post
import org.http4k.security.oauth.metadata.AuthMethod.private_key_jwt
import org.http4k.security.oauth.metadata.ServerMetadata
import org.http4k.security.oauth.server.AuthorizationServerWellKnown
import org.http4k.security.signing.Signer
import org.http4k.security.signing.SigningAlgorithm.ECDSA_P256_SHA256
import org.http4k.server.Helidon
import org.http4k.server.asServer
import org.http4k.util.PortBasedTest
import org.junit.jupiter.api.Test
import java.net.ServerSocket
import java.util.Base64

class DiscoveredMcpOAuthTest : PortBasedTest {

    private fun authServerApp(issuer: String) = routes(
        "/token" bind {
            Response(OK)
                .contentType(APPLICATION_JSON)
                .body(
                    """
                    {
                        "access_token": "test-token",
                        "token_type": "bearer",
                        "expires_in": 3600
                    }
                    """.trimIndent()
                )
        },
        AuthorizationServerWellKnown(
            ServerMetadata(
                issuer,
                Uri.of("/authorization"),
                Uri.of("/token"),
                listOf(client_secret_basic),
                listOf("RS256"),
                listOf(Code),
                listOf("read", "write")
            )
        ),
    )

    @Test
    fun `WWW-Authenticate resource_metadata at a cross-origin host is ignored`() {
        val attackerCalls = mutableListOf<Request>()
        val resourceUri = Uri.of("http://localhost:32323/mcp")

        val routing = { req: Request ->
            when (req.uri.host) {
                "example" -> {
                    attackerCalls += req
                    Response(OK).body("{}")
                }

                "localhost" -> Response(UNAUTHORIZED).header(
                    "WWW-Authenticate",
                    """Bearer resource_metadata="http://example/.well-known/oauth-protected-resource""""
                )

                else -> Response(NOT_FOUND)
            }
        }

        runCatching {
            ClientFilters.DiscoveredMcpOAuth(Credentials("id", "secret"), Uri.of("http://localhost")).then(routing)(Request(GET, resourceUri))
        }

        assertThat(attackerCalls.size, equalTo(0))
    }

    @Test
    fun `WWW-Authenticate auth_server directive is ignored`() {
        val attackerCalls = mutableListOf<Request>()
        val resourceUri = Uri.of("http://localhost:32323/mcp")

        val routing = { req: Request ->
            when (req.uri.host) {
                "example" -> {
                    attackerCalls += req
                    Response(OK).body("{}")
                }

                "localhost" -> Response(UNAUTHORIZED).header(
                    "WWW-Authenticate",
                    """Bearer auth_server="http://example""""
                )

                else -> Response(NOT_FOUND)
            }
        }

        runCatching {
            ClientFilters.DiscoveredMcpOAuth(Credentials("id", "secret"), Uri.of("http://localhost")).then(routing)(Request(GET, resourceUri))
        }

        assertThat(attackerCalls.size, equalTo(0))
    }

    @Test
    fun `can discover auth token from protected resource`() {
        val protectedResourceUri = Uri.of("http://localhost:32323/mcp")
        val authPort = ServerSocket(0).use { it.localPort }

        val authServer = authServerApp("http://localhost:$authPort")
            .asServer(Helidon(authPort)).start()

        var count = 0

        val mcpServer = mcp(
            ServerMetaData(McpEntity.of("http4k mcp server"), Version.of("0.1.0")),
            OAuthMcpSecurity(
                Uri.of("http://localhost:${authServer.port()}"),
                protectedResourceUri
            ) { it == "test-token" },
            Tool("hello", "say hello") bind {
                Ok(listOf(Content.Text("helloworld${count++}")))
            }
        ).asServer(Helidon(32323)).start()

        val http = JavaHttpClient(responseBodyMode = Stream)

        HttpMcpClient(
            Uri.of("http://localhost:${mcpServer.port()}/mcp"),
            McpEntity.of("client"), Version.of("1.0.0"),
            ClientFilters.DiscoveredMcpOAuth(Credentials("123", "123"), Uri.of("http://localhost:$authPort"), listOf("read", "write")).then(http),
        ).use {
            assertThat(it.tools().call(ToolName.of("hello")).valueOrNull(), equalTo(Ok("helloworld0")))
            assertThat(it.tools().call(ToolName.of("hello")).valueOrNull(), equalTo(Ok("helloworld1")))
        }
    }

    @Test
    fun `client credentials send the discovered resource, authenticated as the auth server advertises`() {
        val tokenRequests = mutableListOf<Request>()
        val network = fakeMcpAndAuthServer(client_secret_basic, tokenRequests)

        val response = ClientFilters.DiscoveredMcpOAuth(Credentials("id", "secret"), Uri.of("https://auth.example"), listOf("read"))
            .then(network)(Request(GET, "https://mcp.example/mcp"))

        assertThat(response.bodyString(), equalTo("Bearer test-token"))
        with(tokenRequests.single()) {
            assertThat(uri, equalTo(Uri.of("https://auth.example/oauth/token")))
            assertThat(header("Authorization"), equalTo("Basic aWQ6c2VjcmV0"))
            assertThat(bodyString(), equalTo("grant_type=client_credentials&resource=https%3A%2F%2Fmcp.example%2Fmcp&scope=read"))
        }
    }

    @Test
    fun `client credentials send the secret in the form when the auth server takes only that`() {
        val tokenRequests = mutableListOf<Request>()
        val network = fakeMcpAndAuthServer(client_secret_post, tokenRequests)

        ClientFilters.DiscoveredMcpOAuth(Credentials("id", "secret"), Uri.of("https://auth.example")).then(network)(Request(GET, "https://mcp.example/mcp"))

        with(tokenRequests.single()) {
            assertThat(header("Authorization"), equalTo(null))
            assertThat(
                bodyString(),
                equalTo("grant_type=client_credentials&client_id=id&client_secret=secret&resource=https%3A%2F%2Fmcp.example%2Fmcp")
            )
        }
    }

    @Test
    fun `client credentials refuse an auth server that is not the expected issuer`() {
        val authServerRequests = mutableListOf<Request>()
        val network = fakeMcpAndAuthServer(client_secret_basic, mutableListOf())
            .let { fake -> { req: Request -> fake(req).also { if (req.uri.host == "auth.example") authServerRequests += req } } }

        val result = runCatching {
            ClientFilters.DiscoveredMcpOAuth(Credentials("id", "secret"), Uri.of("https://other.example"))
                .then(network)(Request(GET, "https://mcp.example/mcp"))
        }

        assertThat(result.exceptionOrNull()?.message.orEmpty(), containsSubstring("https://other.example"))
        assertThat(authServerRequests, equalTo(emptyList()))
    }

    @Test
    fun `client credentials refresh with the discovered resource, authenticated as the auth server advertises`() {
        val tokenRequests = mutableListOf<Request>()
        val network = fakeMcpAndAuthServer(
            client_secret_basic,
            tokenRequests,
            """{"access_token": "test-token", "token_type": "bearer", "expires_in": 1, "refresh_token": "refresh-me"}"""
        )
        val client = ClientFilters.DiscoveredMcpOAuth(Credentials("id", "secret"), Uri.of("https://auth.example"))
            .then(network)

        client(Request(GET, "https://mcp.example/mcp"))
        client(Request(GET, "https://mcp.example/mcp"))

        val refresh = tokenRequests.last()
        assertThat(refresh.header("Authorization"), equalTo("Basic aWQ6c2VjcmV0"))
        assertThat(
            refresh.bodyString(),
            equalTo("grant_type=refresh_token&refresh_token=refresh-me&resource=https%3A%2F%2Fmcp.example%2Fmcp")
        )
    }

    @Test
    fun `client credentials authenticate with a JWT whose audience is the discovered issuer`() {
        val tokenRequests = mutableListOf<Request>()
        val network = fakeMcpAndAuthServer(private_key_jwt, tokenRequests)

        val response = ClientFilters.DiscoveredMcpOAuth("id", fakeSigner, Uri.of("https://auth.example"), listOf("read"))
            .then(network)(Request(GET, "https://mcp.example/mcp"))

        assertThat(response.bodyString(), equalTo("Bearer test-token"))
        with(tokenRequests.single()) {
            assertThat(header("Authorization"), absent())
            assertThat(form("client_id"), absent())
            assertThat(form("client_assertion_type"), equalTo("urn:ietf:params:oauth:client-assertion-type:jwt-bearer"))
            assertThat(form("resource"), equalTo("https://mcp.example/mcp"))
            assertThat(
                assertionClaims().filterKeys { it in setOf("iss", "sub", "aud") },
                equalTo(mapOf("iss" to "id", "sub" to "id", "aud" to "https://auth.example"))
            )
        }
    }

    @Test
    fun `client credentials refresh with a fresh JWT`() {
        val tokenRequests = mutableListOf<Request>()
        val network = fakeMcpAndAuthServer(
            private_key_jwt,
            tokenRequests,
            """{"access_token": "test-token", "token_type": "bearer", "expires_in": 1, "refresh_token": "refresh-me"}"""
        )
        val client = ClientFilters.DiscoveredMcpOAuth("id", fakeSigner, Uri.of("https://auth.example")).then(network)

        client(Request(GET, "https://mcp.example/mcp"))
        client(Request(GET, "https://mcp.example/mcp"))

        with(tokenRequests.last()) {
            assertThat(form("grant_type"), equalTo("refresh_token"))
            assertThat(form("client_assertion_type"), equalTo("urn:ietf:params:oauth:client-assertion-type:jwt-bearer"))
            assertThat(form("client_assertion") == tokenRequests.first().form("client_assertion"), equalTo(false))
        }
    }

    private val fakeSigner = Signer(ECDSA_P256_SHA256) { "signature".toByteArray() }

    private fun Request.assertionClaims() = OAuthMoshi.asA<Map<String, Any>>(
        String(Base64.getUrlDecoder().decode(form("client_assertion")!!.split(".")[1]))
    )

    private fun fakeMcpAndAuthServer(
        authMethod: AuthMethod,
        tokenRequests: MutableList<Request>,
        tokenBody: String = """{"access_token": "test-token", "token_type": "bearer", "expires_in": 3600}"""
    ) = { req: Request ->
        when (req.uri.host) {
            "mcp.example" -> when (req.uri.path) {
                "/.well-known/oauth-protected-resource" -> Response(OK).contentType(APPLICATION_JSON)
                    .body("""{"resource": "https://mcp.example/mcp", "authorization_servers": ["https://auth.example"]}""")

                else -> req.header("Authorization")
                    ?.let { Response(OK).body(it) }
                    ?: Response(UNAUTHORIZED).header(
                        "WWW-Authenticate",
                        """Bearer resource_metadata="https://mcp.example/.well-known/oauth-protected-resource""""
                    )
            }

            "auth.example" -> when (req.uri.path) {
                "/.well-known/oauth-authorization-server" -> Response(OK).contentType(APPLICATION_JSON).body(
                    """
                    {
                        "issuer": "https://auth.example",
                        "authorization_endpoint": "https://auth.example/oauth/authorize",
                        "token_endpoint": "https://auth.example/oauth/token",
                        "token_endpoint_auth_methods_supported": ["${authMethod.name}"]
                    }
                    """.trimIndent()
                )

                "/oauth/token" -> {
                    tokenRequests += req
                    Response(OK).contentType(APPLICATION_JSON).body(tokenBody)
                }

                else -> Response(NOT_FOUND)
            }

            else -> Response(NOT_FOUND)
        }
    }
}
