package org.http4k.security.digest

import org.http4k.core.Credentials
import org.http4k.core.MemoryBody
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.security.Nonce
import org.http4k.security.NonceGenerator
import org.http4k.security.digest.Qop.AuthInt
import org.http4k.util.Hex.hex
import java.security.MessageDigest
import java.util.Locale.ROOT

private const val CREDENTIAL_CHARSET_HEADER = "http.auth.credential-charset"

/**
 * For use in clients.  Generates responses to Digest Auth challenges
 */
class DigestAuthReceiver(private val nonceGenerator: NonceGenerator, private val digestMode: DigestMode) {

    private var lastNonce: Nonce? = null
    private var nonceCount: Long = 0
    private var cnonce = nonceGenerator()

    fun getChallengeHeader(response: Response): DigestChallenge? {
        val headerValue = response.header(digestMode.challengeHeaderName) ?: return null
        return DigestChallenge.parse(headerValue)?.takeIf { hashFor(it.algorithm) != null }
    }

    /**
     * Response to the challenge with the given credentials, adding them to the request
     */
    fun authorizeRequest(request: Request, challenge: DigestChallenge, credentials: Credentials): Request {
        if (challenge.nonce == lastNonce) {
            nonceCount++
        } else {
            nonceCount = 1
            cnonce = nonceGenerator()
            lastNonce = challenge.nonce
        }

        val hash = requireNotNull(hashFor(challenge.algorithm)) { "${challenge.algorithm} is not an RFC 7616 algorithm" }
        val digester = MessageDigest.getInstance(hash.jdkName)

        val charset = request.header(CREDENTIAL_CHARSET_HEADER)
            ?.let { charset(it) }
            ?: Charsets.ISO_8859_1

        val digestEncoder = DigestEncoder(digester, charset, hash.session)

        val qop = challenge.qop.firstOrNull()

        val (toSend, entityBody) = when (qop) {
            AuthInt -> request.body.entityBytes().let { request.body(MemoryBody(it)) to it }
            else -> request to ByteArray(0)
        }

        val digest = digestEncoder(
            method = request.method,
            realm = challenge.realm,
            qop = qop,
            username = credentials.user,
            password = credentials.password,
            nonce = challenge.nonce,
            cnonce = cnonce,
            nonceCount = nonceCount,
            digestUri = request.uri.toString(),
            entityBody = entityBody
        )

        val digestCredentials = DigestCredential(
            realm = challenge.realm,
            username = credentials.user,
            digestUri = request.uri.toString(),
            nonce = challenge.nonce,
            response = hex(digest),
            opaque = challenge.opaque,
            nonceCount = nonceCount,
            algorithm = challenge.algorithm ?: digester.algorithm,
            cnonce = cnonce,
            qop = qop
        )

        return toSend.header(digestMode.authHeaderName, digestCredentials.toHeaderValue())
    }
}

private data class Hash(val jdkName: String, val session: Boolean)

private fun hashFor(algorithm: String?) = when (algorithm?.lowercase(ROOT)) {
    null, "md5" -> Hash("MD5", session = false)
    "md5-sess" -> Hash("MD5", session = true)
    "sha-256" -> Hash("SHA-256", session = false)
    "sha-256-sess" -> Hash("SHA-256", session = true)
    "sha-512-256" -> Hash("SHA-512/256", session = false)
    "sha-512-256-sess" -> Hash("SHA-512/256", session = true)
    else -> null
}
