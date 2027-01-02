package org.http4k.security

import org.http4k.core.Uri
import org.http4k.security.oauth.format.OAuthMoshi
import org.http4k.security.signing.Signer
import java.time.Instant
import java.util.Base64

/**
 * A JOSE header (RFC 7515 §4).
 */
internal data class JwsHeader(val alg: String, val typ: String?, val kid: String?, val x5tS256: String?)

/**
 * The registered claims of a JWT (RFC 7519 §4.1) that a client assertion uses.
 */
internal data class JwtClaims(val iss: String, val sub: String, val aud: Uri, val iat: Instant, val exp: Instant, val jti: String)

/**
 * A JWS in compact form (RFC 7515 §7.1).
 */
internal fun Signer.compactJws(header: JwsHeader, claims: JwtClaims): String {
    val signingInput = listOf(OAuthMoshi.asFormatString(header), OAuthMoshi.asFormatString(claims))
        .joinToString(".") { it.toByteArray().base64Url() }
    return "$signingInput.${this(signingInput.toByteArray()).base64Url()}"
}

private fun ByteArray.base64Url() = Base64.getUrlEncoder().withoutPadding().encodeToString(this)
