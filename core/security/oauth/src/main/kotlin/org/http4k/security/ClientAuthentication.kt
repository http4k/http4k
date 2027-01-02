package org.http4k.security

import org.http4k.core.Credentials
import org.http4k.core.Request
import org.http4k.core.body.form
import org.http4k.core.body.toBody
import org.http4k.filter.ClientFilters.CustomBasicAuth.withBasicAuth

/**
 * How a client proves who it is to an authorization server's token endpoint.
 */
fun interface ClientAuthentication {
    fun authenticate(request: Request): Request
}

@Deprecated("Use ClientAuthentication", ReplaceWith("ClientAuthentication", "org.http4k.security.ClientAuthentication"))
typealias AccessTokenFetcherAuthenticator = ClientAuthentication

/**
 * `client_secret_post`: the client id and secret go in the form.
 */
class ClientSecretPost(private val credentials: Credentials) : ClientAuthentication {
    override fun authenticate(request: Request) =
        request.withFormFields("client_id" to credentials.user, "client_secret" to credentials.password)
}

/**
 * `client_secret_basic`: the client id and secret go in an Authorization header.
 */
class ClientSecretBasic(private val credentials: Credentials) : ClientAuthentication {
    override fun authenticate(request: Request) = request.withBasicAuth(credentials)
}

@Deprecated("Use ClientSecretPost", ReplaceWith("ClientSecretPost(credentials)", "org.http4k.security.ClientSecretPost"))
class ClientSecretAccessTokenFetcherAuthenticator(private val credentials: Credentials) : ClientAuthentication {
    constructor(providerConfig: OAuthProviderConfig) : this(providerConfig.credentials)

    override fun authenticate(request: Request) = request.form("client_secret", credentials.password)
}

@Deprecated(
    "Use ClientSecretBasic",
    ReplaceWith("ClientSecretBasic(providerConfig.credentials)", "org.http4k.security.ClientSecretBasic")
)
class BasicAuthAccessTokenFetcherAuthenticator(private val providerConfig: OAuthProviderConfig) : ClientAuthentication {
    override fun authenticate(request: Request) = request.withBasicAuth(providerConfig.credentials)
}

/**
 * Sets each field once: a field already in the form keeps its place and takes the new value.
 */
internal fun Request.withFormFields(vararg fields: Pair<String, String>): Request {
    val values = fields.toMap()
    val existing = form()
    val updated = existing
        .filterIndexed { index, (name, _) -> name !in values || existing.indexOfFirst { it.first == name } == index }
        .map { (name, value) -> name to (values[name] ?: value) }
    val added = fields.filter { (name, _) -> existing.none { it.first == name } }
    return body((updated + added).toBody())
}
