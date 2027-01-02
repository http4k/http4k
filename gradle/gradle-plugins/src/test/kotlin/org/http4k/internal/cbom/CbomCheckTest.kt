package org.http4k.internal.cbom

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.internal.cbom.CryptoAlgorithm.MD5
import org.junit.jupiter.api.Test

class CbomCheckTest {
    private val hashCall = CryptoSite("Sha256.kt", 2, """MessageDigest.getInstance("SHA-256")""", "SHA-256")
    private val aliasCall = CryptoSite("Mac.kt", 3, """Mac.getInstance("HmacSHA256")""", "HmacSHA256")
    private val runTimeCall = CryptoSite("Digest.kt", 9, "MessageDigest.getInstance(hash.jdkName)", null)
    private val providerCall = CryptoSite("Kms.kt", 5, """Signature.getInstance("SHA256withECDSA", crypto)""", "SHA256withECDSA", passesProvider = true)
    private val runTimeProviderCall = CryptoSite("Kms.kt", 73, "Signature.getInstance(javaAlgo, crypto)", null, passesProvider = true)
    private val bouncyCastle = "pkg:maven/org.bouncycastle/bcprov-jdk18on"

    @Test
    fun `calls that name catalogue algorithms need no table`() {
        assertThat(cbomProblems(CryptoTable.NONE, listOf(hashCall, aliasCall)), equalTo(emptyList()))
    }

    @Test
    fun `the catalogue knows the JDK names for raw ECDSA, RSASSA-PSS and Ed25519`() {
        val calls = listOf("SHA256withECDSAinP1363Format", "SHA384withECDSAinP1363Format", "RSASSA-PSS", "Ed25519")
            .mapIndexed { line, name -> CryptoSite("Signer.kt", line, """Signature.getInstance("$name")""", name) }

        assertThat(cbomProblems(CryptoTable.NONE, calls), equalTo(emptyList()))
    }

    @Test
    fun `a name the catalogue does not know is a problem`() {
        val unknown = CryptoSite("Rot.kt", 4, """Cipher.getInstance("ROT13")""", "ROT13")

        assertThat(
            cbomProblems(CryptoTable.NONE, listOf(hashCall, unknown)),
            equalTo(listOf("""Rot.kt:4 Cipher.getInstance("ROT13") names ROT13, which is not in the crypto algorithm catalogue"""))
        )
    }

    @Test
    fun `a call that picks its algorithm at run time needs the algorithms it can pick`() {
        assertThat(cbomProblems(CryptoTable(listOf(MD5)), listOf(runTimeCall)), equalTo(emptyList()))
        assertThat(
            cbomProblems(CryptoTable.NONE, listOf(runTimeCall)),
            equalTo(listOf("Digest.kt:9 MessageDigest.getInstance(hash.jdkName) picks its algorithm at run time, so src/main/cbom/crypto.json must list the algorithms it can pick under atRunTime"))
        )
    }

    @Test
    fun `run-time algorithms with no run-time call are a problem`() {
        assertThat(
            cbomProblems(CryptoTable(listOf(MD5)), listOf(hashCall)),
            equalTo(listOf("src/main/cbom/crypto.json lists atRunTime algorithms, but no crypto call picks its algorithm at run time"))
        )
    }

    @Test
    fun `a call that passes a provider needs the provider named`() {
        assertThat(cbomProblems(CryptoTable(emptyList(), bouncyCastle), listOf(providerCall)), equalTo(emptyList()))
        assertThat(
            cbomProblems(CryptoTable.NONE, listOf(providerCall)),
            equalTo(listOf("""Kms.kt:5 Signature.getInstance("SHA256withECDSA", crypto) passes a provider, so src/main/cbom/crypto.json must name it under provider"""))
        )
    }

    @Test
    fun `a named provider with no call that passes one is a problem`() {
        assertThat(
            cbomProblems(CryptoTable(emptyList(), bouncyCastle), listOf(hashCall)),
            equalTo(listOf("src/main/cbom/crypto.json names a provider, but no crypto call passes one"))
        )
    }

    @Test
    fun `run-time calls that mix the JDK and a passed provider are a problem`() {
        assertThat(
            cbomProblems(CryptoTable(listOf(MD5), bouncyCastle), listOf(runTimeCall, runTimeProviderCall)),
            equalTo(listOf("The run-time crypto calls mix the JDK and a passed provider, so the CBOM cannot tell which one provides the atRunTime algorithms: Digest.kt:9 MessageDigest.getInstance(hash.jdkName), Kms.kt:73 Signature.getInstance(javaAlgo, crypto)"))
        )
    }
}
