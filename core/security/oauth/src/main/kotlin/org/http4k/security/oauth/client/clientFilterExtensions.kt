package org.http4k.security.oauth.client

import dev.forkhandles.result4k.map
import dev.forkhandles.result4k.valueOrNull
import org.http4k.core.Credentials
import org.http4k.core.Filter
import org.http4k.core.HttpHandler
import org.http4k.core.Method.POST
import org.http4k.core.Request
import org.http4k.core.Uri
import org.http4k.core.then
import org.http4k.core.with
import org.http4k.filter.ClientFilters
import org.http4k.filter.ClientFilters.BasicAuth
import org.http4k.lens.WebForm
import org.http4k.security.AccessToken
import org.http4k.security.AccessTokenExtractor
import org.http4k.security.ContentTypeJsonOrForm
import org.http4k.security.CredentialsProvider
import org.http4k.security.ExpiringCredentials
import org.http4k.security.OAuthProviderConfig
import org.http4k.security.OAuthWebForms
import org.http4k.security.OAuthWebForms.clientId
import org.http4k.security.OAuthWebForms.clientSecret
import org.http4k.security.OAuthWebForms.grantType
import org.http4k.security.OAuthWebForms.password
import org.http4k.security.OAuthWebForms.refreshToken
import org.http4k.security.OAuthWebForms.requestForm
import org.http4k.security.OAuthWebForms.scope
import org.http4k.security.OAuthWebForms.username
import org.http4k.security.Refreshing
import org.http4k.security.oauth.core.RefreshToken
import org.http4k.security.oauth.metadata.AuthMethod
import org.http4k.security.oauth.metadata.AuthMethod.client_secret_basic
import org.http4k.security.oauth.metadata.AuthMethod.client_secret_post
import java.time.Clock
import java.time.Duration
import java.time.Instant.MAX

/**
 * Obtains and refreshes OAuth tokens using the standard client_credentials grant from the provider config.
 * Suitable for machine-to-machine scenarios with a client ID and secret.
 */
fun ClientFilters.RefreshingOAuthToken(
    config: OAuthProviderConfig,
    backend: HttpHandler,
    gracePeriod: Duration = Duration.ofSeconds(10),
    clock: Clock = Clock.systemUTC(),
    scopes: List<String> = emptyList(),
    resourceUri: Uri? = null,
) = ClientFilters.RefreshingOAuthToken(
    clientCredentials = config.credentials,
    tokenUri = config.tokenUri,
    backend = backend,
    gracePeriod = gracePeriod,
    clock = clock,
    scopes = scopes,
    resourceUri = resourceUri
)

/**
 * Obtains and refreshes OAuth tokens using the standard client_credentials grant.
 * Suitable for machine-to-machine scenarios with a client ID and secret.
 */
fun ClientFilters.RefreshingOAuthToken(
    clientCredentials: Credentials,
    tokenUri: Uri,
    backend: HttpHandler,
    gracePeriod: Duration = Duration.ofSeconds(10),
    clock: Clock = Clock.systemUTC(),
    scopes: List<String> = emptyList(),
    resourceUri: Uri? = null,
) = ClientFilters.RefreshingOAuthToken(
    clientCredentials = clientCredentials,
    tokenUri = tokenUri,
    backend = backend,
    oAuthFlowFilter = ClientFilters.OAuthClientCredentials(clientCredentials, scopes, resourceUri),
    gracePeriod = gracePeriod,
    clock = clock,
    scopes = scopes,
    resourceUri = resourceUri
)

/**
 * Obtains and refreshes OAuth tokens with a custom initial grant flow but standard client_credentials-based
 * refresh. Use when the initial grant is non-standard but the client has credentials for refreshing tokens.
 */
fun ClientFilters.RefreshingOAuthToken(
    clientCredentials: Credentials,
    tokenUri: Uri,
    backend: HttpHandler,
    oAuthFlowFilter: Filter,
    gracePeriod: Duration = Duration.ofSeconds(10),
    clock: Clock = Clock.systemUTC(),
    tokenExtractor: AccessTokenExtractor = ContentTypeJsonOrForm(),
    scopes: List<String> = emptyList(),
    resourceUri: Uri? = null,
) = RefreshingOAuthToken(
    tokenUri = tokenUri,
    backend = backend,
    oAuthFlowFilter = oAuthFlowFilter,
    oAuthRefreshFilter = { ClientFilters.OAuthRefreshToken(clientCredentials, it, scopes, resourceUri) },
    gracePeriod = gracePeriod,
    clock = clock,
    tokenExtractor = tokenExtractor,
)

/**
 * Obtains and refreshes OAuth tokens with fully pluggable grant and refresh flows. Use for scenarios
 * where neither the initial grant nor refresh use client credentials (e.g. JWT assertions, ID-JAG).
 */
fun ClientFilters.RefreshingOAuthToken(
    tokenUri: Uri,
    backend: HttpHandler,
    oAuthFlowFilter: Filter,
    oAuthRefreshFilter: (RefreshToken) -> Filter,
    gracePeriod: Duration = Duration.ofSeconds(10),
    clock: Clock = Clock.systemUTC(),
    tokenExtractor: AccessTokenExtractor = ContentTypeJsonOrForm(),
): Filter {
    val refresher = CredentialsProvider.Refreshing<AccessToken>(gracePeriod, clock) { token ->
        val filter = token?.refreshToken
            ?.let { oAuthRefreshFilter(it) }
            ?: oAuthFlowFilter

        filter
            .then(backend)(Request(POST, tokenUri))
            .takeIf { it.status.successful }
            ?.let { response -> tokenExtractor(response).map { it.accessToken }.valueOrNull() }
            ?.let {
                ExpiringCredentials(
                    credentials = it,
                    expiry = it.expiresIn?.let { clock.instant().plusSeconds(it) } ?: MAX
                )
            }
    }

    return ClientFilters.BearerAuth(CredentialsProvider { refresher()?.value })
}

/**
 * OAuth Resource Owner Password Credentials grant. Authenticates with both client credentials and
 * end-user username/password. Generally discouraged in favour of authorization code flow, but
 * useful for legacy systems or trusted first-party clients.
 */
fun ClientFilters.OAuthUserCredentials(
    config: OAuthProviderConfig,
    userCredentials: Credentials,
    scopes: List<String>,
    resourceUri: Uri? = null,
) = OAuthUserCredentials(config.credentials, userCredentials, scopes, resourceUri)

/**
 * OAuth Resource Owner Password Credentials grant with explicit client credentials.
 */
fun ClientFilters.OAuthUserCredentials(
    clientCredentials: Credentials,
    userCredentials: Credentials,
    scopes: List<String>,
    resource: Uri? = null
) = Filter { next ->
    {
        next(
            it.with(
                requestForm of WebForm()
                    .with(
                        grantType of "password",
                        clientId of clientCredentials.user,
                        clientSecret of clientCredentials.password,
                        username of userCredentials.user,
                        password of userCredentials.password,
                        OAuthWebForms.resource of resource,
                        scope of scopes.takeIf { scopes -> scopes.isNotEmpty() }?.joinToString(separator = " ")
                    )
            )
        )
    }
}

fun ClientFilters.OAuthClientCredentials(
    config: OAuthProviderConfig,
    scopes: List<String> = emptyList(),
    resourceUri: Uri? = null,
) = OAuthClientCredentials(config.credentials, scopes, resourceUri)

/**
 * OAuth client_credentials grant. [authMethod] says where the secret goes: `client_secret_post` in the form, or
 * `client_secret_basic` in an Authorization header.
 */
fun ClientFilters.OAuthClientCredentials(
    clientCredentials: Credentials,
    scopes: List<String> = emptyList(),
    resource: Uri? = null,
    authMethod: AuthMethod = client_secret_post,
) = clientAuthenticatedTokenRequest(
    "client_credentials", clientCredentials, authMethod,
    OAuthWebForms.resource of resource,
    scope of scopes.takeIf { scopes -> scopes.isNotEmpty() }?.joinToString(separator = " ")
)

/**
 * OAuth JWT Bearer assertion grant (RFC 7523). Used for enterprise auth flows where the client
 * authenticates with a JWT  instead of client credentials.
 */
fun ClientFilters.OAuthJwtAssertion(
    assertion: String,
    scopes: List<String> = emptyList(),
    resource: Uri? = null,
) = Filter { next ->
    {
        next(
            it.with(
                requestForm of WebForm().with(
                    grantType of "urn:ietf:params:oauth:grant-type:jwt-bearer",
                    OAuthWebForms.assertion of assertion,
                    OAuthWebForms.resource of resource,
                    scope of scopes.takeIf { s -> s.isNotEmpty() }?.joinToString(separator = " ")
                )
            )
        )
    }
}

fun ClientFilters.OAuthRefreshToken(
    config: OAuthProviderConfig,
    token: RefreshToken,
    scopes: List<String> = emptyList(),
    resource: Uri? = null,
) = OAuthRefreshToken(config.credentials, token, scopes, resource)

/**
 * OAuth refresh_token grant. [authMethod] says where the secret goes, as for [OAuthClientCredentials].
 */
fun ClientFilters.OAuthRefreshToken(
    clientCredentials: Credentials,
    token: RefreshToken,
    scopes: List<String> = emptyList(),
    resource: Uri? = null,
    authMethod: AuthMethod = client_secret_post,
) = clientAuthenticatedTokenRequest(
    "refresh_token", clientCredentials, authMethod,
    refreshToken of token,
    OAuthWebForms.resource of resource,
    scope of scopes.takeIf { scopes -> scopes.isNotEmpty() }?.joinToString(separator = " ")
)

private fun clientAuthenticatedTokenRequest(
    grant: String,
    clientCredentials: Credentials,
    authMethod: AuthMethod,
    vararg fields: (WebForm) -> WebForm,
): Filter {
    require(authMethod == client_secret_post || authMethod == client_secret_basic) {
        "$grant supports client_secret_post or client_secret_basic, not $authMethod"
    }
    val secretInForm = authMethod == client_secret_post
    val tokenRequest = Filter { next ->
        {
            next(
                it.with(
                    requestForm of WebForm().with(
                        grantType of grant,
                        clientId of clientCredentials.user.takeIf { secretInForm },
                        clientSecret of clientCredentials.password.takeIf { secretInForm },
                        *fields
                    )
                )
            )
        }
    }
    return if (secretInForm) tokenRequest else ClientFilters.BasicAuth(clientCredentials).then(tokenRequest)
}

fun ClientFilters.OAuthOffline(
    config: OAuthProviderConfig,
    refreshToken: RefreshToken,
    backend: HttpHandler,
    accessTokens: AccessTokens = AccessTokens.None(),
    authRequestFilter: Filter = BasicAuth(config.credentials)
) = OAuthOfflineRequestAuthorizer(
    config,
    accessTokens,
    backend,
    authRequestFilter
).toFilter(refreshToken)
