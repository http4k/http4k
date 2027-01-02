package org.http4k.security.oauth.client

import dev.forkhandles.result4k.Failure
import dev.forkhandles.result4k.Result
import dev.forkhandles.result4k.Success
import dev.forkhandles.result4k.flatMap
import dev.forkhandles.result4k.resultFrom
import org.http4k.core.HttpHandler
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Uri
import org.http4k.core.extend
import org.http4k.core.isSameOrigin
import org.http4k.security.oauth.format.OAuthMoshi
import org.http4k.security.oauth.metadata.ResourceMetadata
import org.http4k.security.oauth.metadata.ServerMetadata

data class OAuthAuthorizationServer(val serverUri: Uri, val serverMetadata: ServerMetadata) {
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
        fun fromKnownAuthServer(serverUri: Uri) = AuthServerDiscovery { http: HttpHandler ->
            val uri = serverUri.path("/.well-known/oauth-authorization-server")
            val response = http(Request(GET, uri))

            when {
                response.status.successful -> resultFrom {
                    OAuthMoshi.asA(response.bodyString(), ServerMetadata::class)
                }.flatMap { metadata ->
                    when {
                        serverUri.isSameOrigin(Uri.of(metadata.issuer)) ->
                            Success(OAuthAuthorizationServer(serverUri, metadata))

                        else -> Failure(
                            Exception(
                                "OAuth issuer validation failed: metadata claims issuer='${metadata.issuer}' " +
                                    "but was fetched from '$serverUri' (RFC 8414 §3.3)"
                            )
                        )
                    }
                }

                else -> Failure(Exception("Failed to discover OAuth endpoints from $uri (got ${response.status})"))
            }
        }

        /**
         * Work backwards from the original Url that you are attempting to access. Pass an optional expectedResource
         * when they may differ
         */
        fun fromProtectedResource(
            resourceUri: Uri,
            expectedResource: Uri = resourceUri,
            retrieveAuthServer: (ResourceMetadata) -> Uri = {
                it.authorizationServers?.first() ?: error("No auth servers")
            }
        ) = AuthServerDiscovery { http: HttpHandler ->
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
                .flatMap { resultFrom { retrieveAuthServer(it) } }
                .flatMap { fromKnownAuthServer(it)(http) }
        }
    }
}
