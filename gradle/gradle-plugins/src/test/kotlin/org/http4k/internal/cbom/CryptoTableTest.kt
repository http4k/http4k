package org.http4k.internal.cbom

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import com.natpryce.hamkrest.has
import com.natpryce.hamkrest.throws
import org.http4k.internal.cbom.CryptoAlgorithm.MD5
import org.http4k.internal.cbom.CryptoAlgorithm.SHA_256
import org.junit.jupiter.api.Test

class CryptoTableTest {

    @Test
    fun `reads the algorithms picked at run time`() {
        assertThat(CryptoTable.parse("""{ "atRunTime": ["MD5", "SHA-256"] }"""), equalTo(CryptoTable(listOf(MD5, SHA_256))))
    }

    @Test
    fun `reads the provider that calls pass`() {
        assertThat(
            CryptoTable.parse("""{ "provider": "pkg:maven/org.bouncycastle/bcprov-jdk18on" }"""),
            equalTo(CryptoTable(emptyList(), "pkg:maven/org.bouncycastle/bcprov-jdk18on"))
        )
    }

    @Test
    fun `refuses an algorithm the catalogue does not know`() {
        assertThat(
            { CryptoTable.parse("""{ "atRunTime": ["ROT13"] }""") },
            throws<IllegalArgumentException>(has(Throwable::message, equalTo("ROT13 is not in the crypto algorithm catalogue")))
        )
    }
}
