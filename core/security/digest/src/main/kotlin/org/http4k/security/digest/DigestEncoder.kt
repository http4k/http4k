package org.http4k.security.digest

import org.http4k.core.Body
import org.http4k.core.Method
import org.http4k.security.Nonce
import org.http4k.security.digest.Qop.Auth
import org.http4k.security.digest.Qop.AuthInt
import org.http4k.util.Hex
import java.nio.charset.Charset
import java.security.MessageDigest
import kotlin.text.Charsets.ISO_8859_1

class DigestEncoder(
    private val digester: MessageDigest,
    private val charset: Charset = ISO_8859_1,
    private val session: Boolean = false
) {

    private fun hexDigest(value: String) = Hex.hex(digest(value))
    private fun digest(value: String) = digester.digest(value.toByteArray(charset))

    operator fun invoke(
        realm: String,
        qop: Qop?,
        method: Method,
        username: String,
        password: String,
        nonce: Nonce,
        cnonce: Nonce?,
        nonceCount: Long?,
        digestUri: String,
        entityBody: ByteArray
    ): ByteArray {
        val nc = nonceCount?.toString(16)?.padStart(8, '0')

        val userHash = hexDigest("$username:$realm:$password")
        val ha1 = if (session) hexDigest("$userHash:$nonce:${requireNotNull(cnonce)}") else userHash

        val ha2 = when (qop) {
            AuthInt -> hexDigest("$method:$digestUri:${Hex.hex(digester.digest(entityBody))}")
            else -> hexDigest("$method:$digestUri")
        }

        val response = when (qop) {
            null -> "$ha1:$nonce:$ha2"
            Auth, AuthInt -> "$ha1:$nonce:$nc:$cnonce:${qop.value}:$ha2"
        }
        return digest(response)
    }
}

internal fun Body.entityBytes() = payload.duplicate().let { ByteArray(it.remaining()).also(it::get) }
