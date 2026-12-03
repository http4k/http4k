package org.http4k.internal.cbom

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.internal.cbom.CryptoAlgorithm.MD5
import org.http4k.internal.cbom.CryptoAlgorithm.ML_DSA
import org.junit.jupiter.api.Test
import java.io.File

class CbomTest {
    private val module = CbomModule("org.http4k", "http4k-example", "1.2.3.4")

    @Test
    fun `writes a module's CBOM`() {
        val sites = listOf(
            CryptoSite("org/http4k/Sha256.kt", 2, """MessageDigest.getInstance("SHA-256")""", "SHA-256"),
            CryptoSite("org/http4k/Sha256.kt", 3, """Mac.getInstance("HmacSHA256")""", "HmacSHA256"),
            CryptoSite("org/http4k/Etag.kt", 7, """MessageDigest.getInstance("SHA-256")""", "SHA-256"),
            CryptoSite("org/http4k/Digest.kt", 9, "MessageDigest.getInstance(hash.jdkName)", null)
        )

        assertApproved("writes a module's CBOM", cbomJson(module, CryptoTable(listOf(MD5)), sites))
    }

    @Test
    fun `writes a protocol as a protocol asset`() {
        val site = CryptoSite("org/http4k/Tls.kt", 5, """SSLContext.getInstance("TLS")""", "TLS")

        assertApproved("writes a protocol as a protocol asset", cbomJson(module, CryptoTable.NONE, listOf(site)))
    }

    @Test
    fun `names a passed provider as the provider of the algorithms its calls use`() {
        val sites = listOf(
            CryptoSite("org/http4k/Keys.kt", 3, """MessageDigest.getInstance("SHA-256")""", "SHA-256"),
            CryptoSite("org/http4k/Keys.kt", 4, """KeyPairGenerator.getInstance("RSA")""", "RSA"),
            CryptoSite("org/http4k/Keys.kt", 5, """KeyFactory.getInstance("RSA", crypto)""", "RSA", passesProvider = true),
            CryptoSite("org/http4k/Keys.kt", 6, """Signature.getInstance("SHA256withECDSA", crypto)""", "SHA256withECDSA", passesProvider = true),
            CryptoSite("org/http4k/Keys.kt", 7, "Signature.getInstance(javaAlgo, crypto)", null, passesProvider = true)
        )

        assertApproved(
            "names a passed provider as the provider of the algorithms its calls use",
            cbomJson(module, CryptoTable(listOf(ML_DSA), "pkg:maven/org.bouncycastle/bcprov-jdk18on"), sites)
        )
    }

    @Test
    fun `writes an empty CBOM for a module with no crypto calls`() {
        assertApproved("writes an empty CBOM for a module with no crypto calls", cbomJson(module, CryptoTable.NONE, emptyList()))
    }

    @Test
    fun `an empty CBOM passes the CycloneDX schema`() {
        assertThat(cbomSchemaProblems(cbomJson(module, CryptoTable.NONE, emptyList())), equalTo(emptyList()))
    }

    @Test
    fun `a CBOM naming every catalogue algorithm passes the CycloneDX schema`() {
        val site = CryptoSite("Every.kt", 1, "Factory.getInstance(name)", null)

        assertThat(
            cbomSchemaProblems(cbomJson(module, CryptoTable(CryptoAlgorithm.entries), listOf(site))),
            equalTo(emptyList())
        )
    }

    private fun assertApproved(name: String, actual: String) {
        val approved = javaClass.getResource("$name.approved.json")?.readText()
        if (actual != approved) File("build/approvals/$name.actual.json").apply { parentFile.mkdirs() }.writeText(actual)
        assertThat(actual, equalTo(approved))
    }
}
