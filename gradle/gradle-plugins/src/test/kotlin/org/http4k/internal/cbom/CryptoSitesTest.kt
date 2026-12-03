package org.http4k.internal.cbom

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.junit.jupiter.api.Test

class CryptoSitesTest {

    @Test
    fun `finds each crypto call with its line and the algorithm it names`() {
        val source = """
            object Sha256 {
                fun hash(payload: ByteArray) = MessageDigest.getInstance("SHA-256").digest(payload)
                fun hmac(key: ByteArray) = Mac.getInstance("HmacSHA256").run {
                    init(SecretKeySpec(key, "HmacSHA256"))
                }
            }
        """.trimIndent()

        assertThat(
            cryptoSitesIn("org/http4k/Sha256.kt", source),
            equalTo(
                listOf(
                    CryptoSite("org/http4k/Sha256.kt", 2, """MessageDigest.getInstance("SHA-256")""", "SHA-256"),
                    CryptoSite("org/http4k/Sha256.kt", 3, """Mac.getInstance("HmacSHA256")""", "HmacSHA256"),
                    CryptoSite("org/http4k/Sha256.kt", 4, """SecretKeySpec(key, "HmacSHA256")""", "HmacSHA256")
                )
            )
        )
    }

    @Test
    fun `a call that names its algorithm at run time has no algorithm`() {
        assertThat(
            cryptoSitesIn("Digest.kt", "val digester = MessageDigest.getInstance(hash.jdkName)"),
            equalTo(listOf(CryptoSite("Digest.kt", 1, "MessageDigest.getInstance(hash.jdkName)", null)))
        )
    }

    @Test
    fun `the JDK default and strong SecureRandom name SecureRandom, and a named one names its algorithm`() {
        val source = "SecureRandom(seed)\nSecureRandom.getInstanceStrong()\nSecureRandom.getInstance(\"SHA1PRNG\")"

        assertThat(
            cryptoSitesIn("Random.kt", source).map { it.algorithm },
            equalTo(listOf("SecureRandom", "SecureRandom", "SHA1PRNG"))
        )
    }

    @Test
    fun `a Jetty SslContextFactory names TLS`() {
        val source = "SslContextFactory.Server().apply { keyStorePath = path }\nSslContextFactory.Client(true)"

        assertThat(
            cryptoSitesIn("Jetty.kt", source),
            equalTo(
                listOf(
                    CryptoSite("Jetty.kt", 1, "SslContextFactory.Server()", "TLS"),
                    CryptoSite("Jetty.kt", 2, "SslContextFactory.Client(true)", "TLS")
                )
            )
        )
    }

    @Test
    fun `only a getInstance call with a second argument passes a provider`() {
        val source = listOf(
            "Signature.getInstance(javaAlgo, crypto)",
            "Cipher.getInstance(\"AES\", \"BC\")",
            "Signature.getInstance(pick(a, b))",
            "Signature.getInstance(\"a,b\")",
            "SecretKeySpec(key, \"HmacSHA256\")",
            "SecureRandom(seed)",
            "MessageDigest.getInstance(\"SHA-256\")"
        ).joinToString("\n")

        assertThat(
            cryptoSitesIn("Provider.kt", source).map { it.passesProvider },
            equalTo(listOf(true, true, false, false, false, false, false))
        )
    }

    @Test
    fun `a call split over lines is one site at the line it starts on`() {
        val source = "val random = SecureRandom()\nval kem = KEM.getInstance(\n    \"ML-KEM\",\n    provider\n)"

        assertThat(
            cryptoSitesIn("Kem.kt", source),
            equalTo(
                listOf(
                    CryptoSite("Kem.kt", 1, "SecureRandom()", "SecureRandom"),
                    CryptoSite("Kem.kt", 2, """KEM.getInstance("ML-KEM", provider)""", "ML-KEM", passesProvider = true)
                )
            )
        )
    }
}
