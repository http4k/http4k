package org.http4k.security.oauth.format

import com.squareup.moshi.JsonDataException
import com.squareup.moshi.JsonReader
import com.squareup.moshi.JsonWriter
import org.http4k.format.TypedJsonAdapterFactory
import org.http4k.format.obj
import org.http4k.format.string
import org.http4k.format.stringOrNull
import org.http4k.security.oauth.metadata.JsonWebKey
import org.http4k.security.oauth.metadata.JsonWebKeySet

object JsonWebKeySetMoshiAdapter : TypedJsonAdapterFactory<JsonWebKeySet>(JsonWebKeySet::class.java) {
    override fun toJson(writer: JsonWriter, value: JsonWebKeySet?) {
        when (value) {
            null -> writer.nullValue()

            else -> with(writer) {
                beginObject()
                name("keys")
                beginArray()
                value.keys.forEach { key ->
                    obj(key) {
                        string("kty", kty)
                        string("use", use)
                        string("kid", kid)
                        string("alg", alg)
                        strings("key_ops", key_ops)
                        string("n", n)
                        string("e", e)
                        string("crv", crv)
                        string("x", x)
                        string("y", y)
                        string("pub", pub)
                        strings("x5c", x5c)
                        string("x5t", x5t)
                        string("x5t#S256", `x5t#S256`)
                    }
                }
                endArray()
                endObject()
            }
        }
    }

    override fun fromJson(reader: JsonReader): JsonWebKeySet {
        val keys = mutableListOf<JsonWebKey>()

        with(reader) {
            beginObject()
            while (hasNext()) {
                when (nextName()) {
                    "keys" -> {
                        beginArray()
                        while (hasNext()) {
                            keys.add(readKey())
                        }
                        endArray()
                    }

                    else -> skipValue()
                }
            }
            endObject()
        }

        return JsonWebKeySet(keys)
    }

    private val stringMembers = setOf("kty", "use", "kid", "alg", "n", "e", "crv", "x", "y", "pub", "x5t", "x5t#S256")
    private val listMembers = setOf("key_ops", "x5c")

    private fun JsonReader.readKey(): JsonWebKey {
        val strings = mutableMapOf<String, String?>()
        val lists = mutableMapOf<String, List<String>>()

        beginObject()
        while (hasNext()) {
            when (val name = nextName()) {
                in stringMembers -> strings[name] = stringOrNull()
                in listMembers -> lists[name] = readStrings()
                else -> skipValue()
            }
        }
        endObject()

        return JsonWebKey(
            kty = strings["kty"] ?: throw JsonDataException("kty was null"),
            use = strings["use"],
            kid = strings["kid"],
            alg = strings["alg"],
            n = strings["n"],
            e = strings["e"],
            x5c = lists["x5c"],
            x5t = strings["x5t"],
            `x5t#S256` = strings["x5t#S256"],
            key_ops = lists["key_ops"],
            crv = strings["crv"],
            x = strings["x"],
            y = strings["y"],
            pub = strings["pub"]
        )
    }

    private fun JsonReader.readStrings(): List<String> {
        val values = mutableListOf<String>()
        beginArray()
        while (hasNext()) values.add(nextString())
        endArray()
        return values
    }

    private fun JsonWriter.strings(name: String, values: List<String>?) {
        values?.let {
            name(name)
            beginArray()
            it.forEach(::value)
            endArray()
        }
    }
}
