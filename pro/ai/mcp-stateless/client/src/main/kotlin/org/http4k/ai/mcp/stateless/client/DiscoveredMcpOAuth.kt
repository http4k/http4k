/*
 * Copyright (c) 2025-present http4k Ltd. All rights reserved.
 * Licensed under the http4k Commercial License: https://http4k.org/commercial-license
 * SPDX-License-Identifier: LicenseRef-http4k-Commercial
 */
package org.http4k.ai.mcp.stateless.client

import dev.forkhandles.result4k.onFailure
import org.http4k.core.Credentials
import org.http4k.core.Filter
import org.http4k.core.HttpHandler
import org.http4k.core.NoOp
import org.http4k.core.Status.Companion.UNAUTHORIZED
import org.http4k.core.Uri
import org.http4k.core.WwwAuthenticate
import org.http4k.core.isSameOrigin
import org.http4k.core.then
import org.http4k.filter.ClientFilters
import org.http4k.lens.Header.WWW_AUTHENTICATE
import org.http4k.security.ClientAuthentication
import org.http4k.security.PrivateKeyJwt
import org.http4k.security.oauth.client.AuthServerDiscovery
import org.http4k.security.oauth.client.AuthServerDiscovery.Companion.fromProtectedResource
import org.http4k.security.oauth.client.OAuthAuthorizationServer
import org.http4k.security.oauth.client.OAuthClientCredentials
import org.http4k.security.oauth.client.OAuthRefreshToken
import org.http4k.security.oauth.client.RefreshingOAuthToken
import org.http4k.security.oauth.core.RefreshToken
import org.http4k.security.signing.Signer
import java.time.Clock

/**
 * MCP OAuth Client filter using the standard client_credentials grant. Suitable for machine-to-machine
 * scenarios where the client has a client ID and secret. Discovers the authorization server automatically
 * from the MCP resource server's WWW-Authenticate header or .well-known endpoint (SEP-985 fallback), then
 * requests a token for the discovered resource, sending the secret as the authorization server advertises.
 * The secret goes only to [expectedIssuer], the authorization server that issued the credentials.
 */
fun ClientFilters.DiscoveredMcpOAuth(
    clientCredentials: Credentials,
    expectedIssuer: Uri,
    scopes: List<String> = emptyList(),
    clock: Clock = Clock.systemUTC()
): Filter = clientCredentialsMcpOAuth({ it.clientSecretAuthentication(clientCredentials) }, expectedIssuer, scopes, clock)

/**
 * MCP OAuth Client filter using the client_credentials grant, authenticated with a JWT signed by [signer]
 * (`private_key_jwt`). Its audience is the discovered authorization server's issuer, which must be [expectedIssuer].
 */
fun ClientFilters.DiscoveredMcpOAuth(
    clientId: String,
    signer: Signer,
    expectedIssuer: Uri,
    scopes: List<String> = emptyList(),
    options: PrivateKeyJwt.Options = PrivateKeyJwt.Options(),
    clock: Clock = Clock.systemUTC()
): Filter = clientCredentialsMcpOAuth(
    { PrivateKeyJwt(clientId, signer, Uri.of(it.serverMetadata.issuer), options, clock) },
    expectedIssuer,
    scopes,
    clock
)

/**
 * MCP OAuth Client filter with a custom initial grant flow but standard client_credentials-based refresh.
 * Use when the initial token acquisition uses a non-standard grant (e.g. JWT assertion for ID-JAG)
 * but the client still has credentials for refreshing tokens.
 */
fun ClientFilters.DiscoveredMcpOAuth(
    clientCredentials: Credentials,
    oAuthFlowFilter: Filter,
    clock: Clock = Clock.systemUTC()
) = DiscoveredMcpOAuth(
    oAuthFlowFilter,
    { ClientFilters.OAuthRefreshToken(clientCredentials, it) },
    clock
)

/**
 * MCP OAuth Client filter with fully pluggable grant and refresh flows. Use for enterprise auth scenarios
 * where neither the initial grant nor the refresh use client credentials.
 * Both the initial token acquisition and token refresh are controlled by the provided filters.
 */
fun ClientFilters.DiscoveredMcpOAuth(
    oAuthFlowFilter: Filter,
    oAuthRefreshFilter: (RefreshToken) -> Filter,
    clock: Clock = Clock.systemUTC()
): Filter = discoveredMcpOAuth({ oAuthFlowFilter }, { _, refreshToken -> oAuthRefreshFilter(refreshToken) }, clock, null)

private fun clientCredentialsMcpOAuth(
    clientAuthentication: (OAuthAuthorizationServer) -> ClientAuthentication,
    expectedIssuer: Uri,
    scopes: List<String>,
    clock: Clock
) = discoveredMcpOAuth(
    { server -> ClientFilters.OAuthClientCredentials(clientAuthentication(server), scopes, server.resource) },
    { server, refreshToken ->
        ClientFilters.OAuthRefreshToken(clientAuthentication(server), refreshToken, resource = server.resource)
    },
    clock,
    expectedIssuer
)

private fun discoveredMcpOAuth(
    grant: (OAuthAuthorizationServer) -> Filter,
    refresh: (OAuthAuthorizationServer, RefreshToken) -> Filter,
    clock: Clock,
    expectedIssuer: Uri?
) = object : Filter {
    private var auth = Filter.NoOp

    override fun invoke(next: HttpHandler): HttpHandler = { request ->
        val response = auth.then(next)(request)
        when {
            response.status == UNAUTHORIZED -> {
                val wwwAuthenticate = WWW_AUTHENTICATE(response)
                auth = wwwAuthenticate
                    ?.let { authFromProtectedResource(it, next, request.uri) }
                    ?: authFromWellKnown(next, request.uri)
                auth.then(next)(request)
            }

            else -> response
        }
    }

    private fun authFromProtectedResource(
        wwwAuthenticate: WwwAuthenticate,
        next: HttpHandler,
        resourceUri: Uri,
    ): Filter {
        val rawResourceMetadata = wwwAuthenticate["resource_metadata"] ?: return authFromWellKnown(next, resourceUri)
        val resourceMetadataUri = Uri.of(rawResourceMetadata)
        val resolvedMetadataUri =
            if (resourceMetadataUri.scheme == "") resourceUri.path(resourceMetadataUri.path) else resourceMetadataUri

        if (!resolvedMetadataUri.isSameOrigin(resourceUri)) return authFromWellKnown(next, resourceUri)

        return tokenFrom(fromProtectedResource(resolvedMetadataUri, resourceUri, expectedIssuer), next)
    }

    private fun authFromWellKnown(next: HttpHandler, resourceUri: Uri) =
        tokenFrom(
            fromProtectedResource(resourceUri.path("/.well-known/oauth-protected-resource"), resourceUri, expectedIssuer),
            next
        )

    private fun tokenFrom(discovery: AuthServerDiscovery, next: HttpHandler): Filter {
        val server = discovery(next).onFailure { throw it.reason }
        return ClientFilters.RefreshingOAuthToken(
            tokenUri = server.tokenUri,
            backend = next,
            oAuthFlowFilter = grant(server),
            oAuthRefreshFilter = { refresh(server, it) },
            clock = clock,
        )
    }
}
