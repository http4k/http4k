package org.http4k.security.oauth.format

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.core.ContentType.Companion.APPLICATION_JSON
import org.http4k.security.oauth.metadata.JsonWebKey
import org.http4k.security.oauth.metadata.JsonWebKeySet
import org.http4k.testing.Approver
import org.http4k.testing.JsonApprovalTest
import org.http4k.testing.assertApproved
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(JsonApprovalTest::class)
class JsonWebKeySetMoshiAdapterTest {
    private val marshaller = OAuthMoshi

    @Test
    fun `key set with every field populated survives a JSON round trip`(approver: Approver) {
        val keySet = JsonWebKeySet(
            keys = listOf(
                JsonWebKey(
                    kty = "RSA",
                    use = "sig",
                    kid = "rsa-1",
                    alg = "RS256",
                    n = "n-value",
                    e = "AQAB",
                    x5c = listOf("cert1", "cert2"),
                    x5t = "thumb1",
                    `x5t#S256` = "thumb256",
                    key_ops = listOf("verify")
                ),
                JsonWebKey(kty = "EC", kid = "ec-1", alg = "ES256", crv = "P-256", x = "x-value", y = "y-value"),
                JsonWebKey(kty = "AKP", kid = "pq-1", alg = "ML-DSA-65", pub = "pub-value")
            )
        )

        val json = marshaller.asFormatString(keySet)

        approver.assertApproved(json, APPLICATION_JSON)
        assertThat(marshaller.asA<JsonWebKeySet>(json), equalTo(keySet))
    }

    @Test
    fun `ignores members it does not model`() {
        val json = """{
            "keys": [
                {
                    "kty": "EC",
                    "crv": "P-256",
                    "x": "MKBCTNIcKUSDii11ySs3526iDZ8AiTo7Tu6KPAqv7D4",
                    "y": "4Etl6SRW2YiLUrN5vfvVHuhp7x8PxltmWWlbbM4IFyM",
                    "use": "enc",
                    "kid": "1",
                    "key_ops": ["verify", "encrypt"],
                    "unknown_string": "ignored",
                    "unknown_object": {"nested": ["a", 1, true, null]},
                    "unknown_array": [{"a": 1}],
                    "unknown_number": 42
                },
                {
                    "kty": "OKP",
                    "crv": "Ed25519",
                    "x": "11qYAYKxCrfVS_7TyWQHOg7hcvPapiMlrwIaaPcHURo"
                }
            ]
        }"""

        assertThat(
            marshaller.asA(json), equalTo(
                JsonWebKeySet(
                    keys = listOf(
                        JsonWebKey(
                            kty = "EC",
                            use = "enc",
                            kid = "1",
                            key_ops = listOf("verify", "encrypt"),
                            crv = "P-256",
                            x = "MKBCTNIcKUSDii11ySs3526iDZ8AiTo7Tu6KPAqv7D4",
                            y = "4Etl6SRW2YiLUrN5vfvVHuhp7x8PxltmWWlbbM4IFyM"
                        ),
                        JsonWebKey(
                            kty = "OKP",
                            crv = "Ed25519",
                            x = "11qYAYKxCrfVS_7TyWQHOg7hcvPapiMlrwIaaPcHURo"
                        )
                    )
                )
            )
        )
    }

    @Test
    fun `reads a post-quantum key without its private seed`() {
        val json = """{
            "keys": [
                {
                    "kty": "AKP",
                    "alg": "ML-DSA-44",
                    "kid": "pq-1",
                    "pub": "pub-value",
                    "priv": "priv-value"
                }
            ]
        }"""

        assertThat(
            marshaller.asA(json),
            equalTo(JsonWebKeySet(keys = listOf(JsonWebKey(kty = "AKP", alg = "ML-DSA-44", kid = "pq-1", pub = "pub-value"))))
        )
    }
}
