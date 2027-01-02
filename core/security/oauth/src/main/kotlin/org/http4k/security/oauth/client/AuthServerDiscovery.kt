package org.http4k.security.oauth.client

import dev.forkhandles.result4k.Failure
import dev.forkhandles.result4k.Result
import dev.forkhandles.result4k.Success
import dev.forkhandles.result4k.flatMap
import dev.forkhandles.result4k.map
import dev.forkhandles.result4k.resultFrom
import org.http4k.core.Credentials
import org.http4k.core.HttpHandler
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Uri
import org.http4k.core.extend
import org.http4k.core.isSameOrigin
import org.http4k.security.ClientAuthentication
import org.http4k.security.ClientSecretBasic
import org.http4k.security.ClientSecretPost
import org.http4k.security.oauth.format.OAuthMoshi
import org.http4k.security.oauth.metadata.AuthMethod.client_secret_basic
import org.http4k.security.oauth.metadata.ResourceMetadata
import org.http4k.security.oauth.metadata.ServerMetadata

data class OAuthAuthorizationServer(
    val serverUri: Uri,
    val serverMetadata: ServerMetadata,
    val resource: Uri?,
) {
    constructor(serverUri: Uri, serverMetadata: ServerMetadata) : this(serverUri, serverMetadata, null)

    fun clientSecretAuthentication(credentials: Credentials): ClientAuthentication =
        when {
            serverMetadata.token_endpoint_auth_methods_supported.let { it.isEmpty() || client_secret_basic in it } ->
                ClientSecretBasic(credentials)

            else -> ClientSecretPost(credentials)
        }

    val tokenUri: Uri
        get() = serverMetadata.token_endpoint.takeIf { it.host.isNotEmpty() }
            ?: serverUri.extend(serverMetadata.token_endpoint)
}

private fun Uri.matchesResource(resourceUri: Uri): Boolean {
    val pathMatches = resourceUri.path.matchesAtSegmentBoundary(path)
    return when (scheme) {
        "" -> path.isNotEmpty() && path != "/" && pathMatches
        else -> isSameOrigin(resourceUri) && pathMatches
    }
}

private fun Uri.metadataLocations(): List<Uri> {
    val issuerPath = path.trimEnd('/')
    val origin = copy(path = "", query = "", fragment = "")
    return when {
        issuerPath.isEmpty() -> listOf(
            origin.path("/.well-known/oauth-authorization-server"),
            origin.path("/.well-known/openid-configuration"),
        )

        else -> listOf(
            origin.path("/.well-known/oauth-authorization-server$issuerPath"),
            origin.path("/.well-known/openid-configuration$issuerPath"),
            origin.path("$issuerPath/.well-known/openid-configuration"),
        )
    }
}

private fun Uri.isIdenticalIssuer(issuer: Uri) = isSameOrigin(issuer) && path == issuer.path

private fun Uri.isIssuerIdentifier() = scheme.isNotEmpty() && host.isNotEmpty() && query.isEmpty() && fragment.isEmpty()

private fun Uri.asExpectedIssuer(expectedIssuer: Uri?): Result<Uri, Exception> = when {
    expectedIssuer == null || isIdenticalIssuer(expectedIssuer) -> Success(this)
    else -> Failure(Exception("Auth server '$this' is not the expected issuer '$expectedIssuer'"))
}

private fun Uri.resolvedAgainst(base: Uri) = takeIf { scheme.isNotEmpty() } ?: base.path(path)

private fun String.matchesAtSegmentBoundary(base: String): Boolean {
    val normalizedBase = base.trimEnd('/')
    return this == base || this == normalizedBase || startsWith("$normalizedBase/")
}

/**
 * How an authentication client can get the information about the authorization server
 */
fun interface AuthServerDiscovery {
    operator fun invoke(http: HttpHandler): Result<OAuthAuthorizationServer, Exception>

    companion object {
        /**
         * Fetch the metadata of a known issuer from the locations RFC 8414 and the MCP authorization spec give, in
         * order, and use the first that answers. Its issuer must be identical to [serverUri].
         */
        fun fromKnownAuthServer(serverUri: Uri) = AuthServerDiscovery { http: HttpHandler ->
            val locations = serverUri.metadataLocations()
            locations.asSequence()
                .map { http(Request(GET, it)) }
                .firstOrNull { it.status.successful }
                ?.let { response ->
                    resultFrom { OAuthMoshi.asA(response.bodyString(), ServerMetadata::class) }
                        .flatMap { metadata ->
                            when {
                                serverUri.isIdenticalIssuer(Uri.of(metadata.issuer)) ->
                                    Success(OAuthAuthorizationServer(serverUri, metadata))

                                else -> Failure(
                                    Exception(
                                        "OAuth issuer validation failed: metadata claims issuer='${metadata.issuer}' " +
                                            "but was fetched for '$serverUri' (RFC 8414 §3.3)"
                                    )
                                )
                            }
                        }
                }
                ?: Failure(Exception("Failed to discover OAuth endpoints from ${locations.joinToString()}"))
        }

        /**
         * Work backwards from the original Url that you are attempting to access. Pass an optional expectedResource
         * when they may differ, and an expectedIssuer to use only the auth server that issued your credentials.
         */
        fun fromProtectedResource(
            resourceUri: Uri,
            expectedResource: Uri = resourceUri,
            expectedIssuer: Uri? = null,
            retrieveAuthServer: (ResourceMetadata) -> Uri = { metadata ->
                val listed = metadata.authorizationServers.orEmpty()
                when (expectedIssuer) {
                    null -> listed.firstOrNull() ?: error("No auth servers")

                    else -> listed.firstOrNull { it.isIdenticalIssuer(expectedIssuer) }
                        ?: error("No listed auth server is the expected issuer '$expectedIssuer'")
                }
            }
        ): AuthServerDiscovery {
            require(expectedIssuer?.isIssuerIdentifier() ?: true) {
                "expectedIssuer must be a whole URL with no query or fragment, not '$expectedIssuer' (RFC 8414 §2)"
            }
            return AuthServerDiscovery { http: HttpHandler ->
                val uri = resourceUri.path("/.well-known/oauth-protected-resource")
                val response = http(Request(GET, uri))
                when {
                    response.status.successful -> Success(OAuthMoshi.asA(response.bodyString(), ResourceMetadata::class))
                    else -> Failure(Exception("Failed to discover OAuth endpoints from $uri (got ${response.status})"))
                }
                    .flatMap { metadata ->
                        when {
                            metadata.resource.matchesResource(expectedResource) -> Success(metadata)

                            else -> Failure(
                                Exception(
                                    "Resource metadata validation failed: metadata claims resource='${metadata.resource}' " +
                                        "but expected '$expectedResource' (RFC 9728 §3.3)"
                                )
                            )
                        }
                    }
                    .flatMap { metadata ->
                        resultFrom { retrieveAuthServer(metadata) }
                            .flatMap { it.asExpectedIssuer(expectedIssuer) }
                            .flatMap { fromKnownAuthServer(it)(http) }
                            .map { it.copy(resource = metadata.resource.resolvedAgainst(expectedResource)) }
                    }
            }
        }
    }
}
