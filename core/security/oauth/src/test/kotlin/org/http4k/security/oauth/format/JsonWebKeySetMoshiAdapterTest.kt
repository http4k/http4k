package org.http4k.security.oauth.format

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.core.ContentType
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
    fun `deserialize with minimal fields`() {
        val json = """{
            "keys": [{
                "kty": "RSA"
            }]
        }"""

        assertThat(
            marshaller.asA(json), equalTo(
                JsonWebKeySet(
                    keys = listOf(
                        JsonWebKey(
                            kty = "RSA"
                        )
                    )
                )
            )
        )
    }

    @Test
    fun `deserialize with full fields`() {
        val json = """{
            "keys": [{
                "kty": "RSA",
                "use": "sig",
                "kid": "2011-04-29",
                "alg": "RS256",
                "n": "0vx7agoebGcQSuuPiLJXZptN9nndrQmbXEps2aiAFbWhM78LhWx4cbbfAAtVT86zwu1RK7aPFFxuhDR1L6tSoc_BJECPebWKRXjBZCiFV4n3oknjhMstn64tZ_2W-5JsGY4Hc5n9yBXArwl93lqt7_RN5w6Cf0h4QyQ5v-65YGjQR0_FDW2QvzqY368QQMicAtaSqzs8KJZgnYb9c7d0zgdAZHzu6qMQvRL5hajrn1n91CbOpbISD08qNLyrdkt-bFTWhAI4vMQFh6WeZu0fM4lFd2NcRwr3XPksINHaQ-G_xBniIqbw0Ls1jF44-csFCur-kEgU8awapJzKnqDKgw",
                "e": "AQAB",
                "x5c": ["cert1", "cert2"],
                "x5t": "thumb1",
                "x5t#S256": "thumb256"
            }]
        }"""

        assertThat(
            marshaller.asA(json), equalTo(
                JsonWebKeySet(
                    keys = listOf(
                        JsonWebKey(
                            kty = "RSA",
                            use = "sig",
                            kid = "2011-04-29",
                            alg = "RS256",
                            n = "0vx7agoebGcQSuuPiLJXZptN9nndrQmbXEps2aiAFbWhM78LhWx4cbbfAAtVT86zwu1RK7aPFFxuhDR1L6tSoc_BJECPebWKRXjBZCiFV4n3oknjhMstn64tZ_2W-5JsGY4Hc5n9yBXArwl93lqt7_RN5w6Cf0h4QyQ5v-65YGjQR0_FDW2QvzqY368QQMicAtaSqzs8KJZgnYb9c7d0zgdAZHzu6qMQvRL5hajrn1n91CbOpbISD08qNLyrdkt-bFTWhAI4vMQFh6WeZu0fM4lFd2NcRwr3XPksINHaQ-G_xBniIqbw0Ls1jF44-csFCur-kEgU8awapJzKnqDKgw",
                            e = "AQAB",
                            x5c = listOf("cert1", "cert2"),
                            x5t = "thumb1",
                            `x5t#S256` = "thumb256"
                        )
                    )
                )
            )
        )
    }

    @Test
    fun `deserialize multiple keys`() {
        val json = """{
            "keys": [
                {"kty": "RSA", "kid": "key1"},
                {"kty": "EC", "kid": "key2"}
            ]
        }"""

        assertThat(
            marshaller.asA(json), equalTo(
                JsonWebKeySet(
                    keys = listOf(
                        JsonWebKey(kty = "RSA", kid = "key1"),
                        JsonWebKey(kty = "EC", kid = "key2")
                    )
                )
            )
        )
    }

    @Test
    fun `deserialize elliptic curve and octet keys, key_ops and members it does not model`() {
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
    fun `serialize elliptic curve and octet keys`(approver: Approver) {
        val data = JsonWebKeySet(
            keys = listOf(
                JsonWebKey(
                    kty = "EC",
                    use = "sig",
                    kid = "ec-1",
                    alg = "ES256",
                    key_ops = listOf("verify"),
                    crv = "P-256",
                    x = "x-value",
                    y = "y-value"
                ),
                JsonWebKey(
                    kty = "OKP",
                    kid = "okp-1",
                    alg = "EdDSA",
                    crv = "Ed25519",
                    x = "x-value"
                )
            )
        )

        approver.assertApproved(marshaller.asFormatString(data), ContentType.APPLICATION_JSON)
    }

    @Test
    fun `deserialize a post-quantum key with its public key and without its private seed`() {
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

    @Test
    fun `serialize post-quantum key`(approver: Approver) {
        val data = JsonWebKeySet(keys = listOf(JsonWebKey(kty = "AKP", use = "sig", kid = "pq-1", alg = "ML-DSA-65", pub = "pub-value")))

        approver.assertApproved(marshaller.asFormatString(data), ContentType.APPLICATION_JSON)
    }

    @Test
    fun `serialize full key`(approver: Approver) {
        val data = JsonWebKeySet(
            keys = listOf(
                JsonWebKey(
                    kty = "RSA",
                    use = "sig",
                    kid = "2011-04-29",
                    alg = "RS256",
                    n = "n-value",
                    e = "AQAB",
                    x5c = listOf("cert1", "cert2"),
                    x5t = "thumb1",
                    `x5t#S256` = "thumb256"
                )
            )
        )

        approver.assertApproved(marshaller.asFormatString(data), ContentType.APPLICATION_JSON)
    }

    @Test
    fun `serialize minimal key`(approver: Approver) {
        val data = JsonWebKeySet(
            keys = listOf(
                JsonWebKey(
                    kty = "RSA"
                )
            )
        )

        approver.assertApproved(marshaller.asFormatString(data), ContentType.APPLICATION_JSON)
    }
}
