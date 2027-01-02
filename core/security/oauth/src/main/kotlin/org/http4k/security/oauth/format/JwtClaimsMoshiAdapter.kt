package org.http4k.security.oauth.format

import com.squareup.moshi.JsonDataException
import com.squareup.moshi.JsonReader
import com.squareup.moshi.JsonWriter
import org.http4k.core.Uri
import org.http4k.format.TypedJsonAdapterFactory
import org.http4k.format.number
import org.http4k.format.obj
import org.http4k.format.string
import org.http4k.format.stringOrNull
import org.http4k.security.JwtClaims
import java.time.Instant

/**
 * Writes `iat` and `exp` as NumericDate: whole seconds since the epoch (RFC 7519 §2).
 */
internal object JwtClaimsMoshiAdapter : TypedJsonAdapterFactory<JwtClaims>(JwtClaims::class.java) {
    override fun toJson(writer: JsonWriter, value: JwtClaims?) {
        when (value) {
            null -> writer.nullValue()

            else -> with(writer) {
                obj(value) {
                    string("iss", iss)
                    string("sub", sub)
                    string("aud", aud.toString())
                    number("iat", iat.epochSecond)
                    number("exp", exp.epochSecond)
                    string("jti", jti)
                }
            }
        }
    }

    override fun fromJson(reader: JsonReader): JwtClaims {
        val values = mutableMapOf<String, String?>()
        with(reader) {
            beginObject()
            while (hasNext()) {
                values[nextName()] = stringOrNull()
            }
            endObject()
        }

        return with(values) {
            JwtClaims(
                required("iss"),
                required("sub"),
                Uri.of(required("aud")),
                Instant.ofEpochSecond(long("iat") ?: throw JsonDataException("iat was null")),
                Instant.ofEpochSecond(long("exp") ?: throw JsonDataException("exp was null")),
                required("jti")
            )
        }
    }

    private fun Map<String, String?>.required(name: String) = string(name) ?: throw JsonDataException("$name was null")
}
