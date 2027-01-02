package org.http4k.security

import org.http4k.core.Request
import org.http4k.core.Uri
import org.http4k.security.signing.Signer
import java.time.Clock
import java.time.Duration
import java.util.UUID

/**
 * `private_key_jwt` (RFC 7523): each request carries a fresh JWT, signed with the client's key, that names the client
 * and has [audience] as its only audience. MCP and RFC 10070 use the auth server's issuer there; some servers want
 * their token endpoint. An HMAC signer makes it `client_secret_jwt`.
 */
class PrivateKeyJwt(
    private val clientId: String,
    private val signer: Signer,
    private val audience: Uri,
    private val options: Options = Options(),
    private val clock: Clock = Clock.systemUTC(),
    private val jwtId: () -> String = { UUID.randomUUID().toString() },
) : ClientAuthentication {

    /**
     * [keyId] and [x5tS256] tell the server which registered key signed the JWT. [sendClientId] also puts the client
     * id in the form, which some servers require.
     */
    data class Options(
        val lifetime: Duration = Duration.ofMinutes(1),
        val keyId: String? = null,
        val x5tS256: String? = null,
        val type: String = "client-authentication+jwt",
        val sendClientId: Boolean = false,
    )

    override fun authenticate(request: Request) = request.withFormFields(
        *listOfNotNull(
            ("client_id" to clientId).takeIf { options.sendClientId },
            "client_assertion_type" to "urn:ietf:params:oauth:client-assertion-type:jwt-bearer",
            "client_assertion" to assertion()
        ).toTypedArray()
    )

    private fun assertion() = clock.instant().let { now ->
        signer.compactJws(
            JwsHeader(signer.algorithm.jwsName, options.type, options.keyId, options.x5tS256),
            JwtClaims(iss = clientId, sub = clientId, aud = audience, iat = now, exp = now + options.lifetime, jti = jwtId())
        )
    }
}
