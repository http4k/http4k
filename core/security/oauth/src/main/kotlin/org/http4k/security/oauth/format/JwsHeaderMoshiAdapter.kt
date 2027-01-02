package org.http4k.security.oauth.format

import com.squareup.moshi.JsonDataException
import com.squareup.moshi.JsonReader
import com.squareup.moshi.JsonWriter
import org.http4k.format.TypedJsonAdapterFactory
import org.http4k.format.obj
import org.http4k.format.string
import org.http4k.format.stringOrNull
import org.http4k.security.JwsHeader

internal object JwsHeaderMoshiAdapter : TypedJsonAdapterFactory<JwsHeader>(JwsHeader::class.java) {
    override fun toJson(writer: JsonWriter, value: JwsHeader?) {
        when (value) {
            null -> writer.nullValue()

            else -> with(writer) {
                obj(value) {
                    string("alg", alg)
                    string("typ", typ)
                    string("kid", kid)
                    string("x5t#S256", x5tS256)
                }
            }
        }
    }

    override fun fromJson(reader: JsonReader): JwsHeader {
        val values = mutableMapOf<String, String?>()
        with(reader) {
            beginObject()
            while (hasNext()) {
                values[nextName()] = stringOrNull()
            }
            endObject()
        }

        return with(values) {
            JwsHeader(
                string("alg") ?: throw JsonDataException("alg was null"),
                string("typ"),
                string("kid"),
                string("x5t#S256")
            )
        }
    }
}
