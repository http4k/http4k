package org.http4k.security.digest

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import com.natpryce.hamkrest.has
import com.natpryce.hamkrest.throws
import org.http4k.core.Credentials
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.security.Nonce
import org.http4k.security.digest.DigestMode.Standard
import org.http4k.util.Hex
import org.junit.jupiter.api.Test
import java.security.MessageDigest
import kotlin.text.Charsets.ISO_8859_1

class DigestAuthReceiverTest {
    private val realm = "http-auth@example.org"
    private val nonce = "7ypf/xlj9XXwfDPEoM4URrv/xwf94BcCAzFZH4GiTo0v"
    private val cnonce = "f2/wE4q74E6zIJEtWaHKaf5wv/H5QzzpXusqGemxURZJ"
    private val credentials = Credentials("Mufasa", "Circle of Life")

    @Test
    fun `answers the RFC 7616 MD5 example`() {
        assertThat(responseTo("MD5"), equalTo("8ca523f5e9506fed4657c9700eebdbec"))
    }

    @Test
    fun `answers the RFC 7616 SHA-256 example`() {
        assertThat(
            responseTo("SHA-256"),
            equalTo("753927fa0e85d155564e2e272a28d1802ca10daf4496794697cf8db5856cb6c1")
        )
    }

    @Test
    fun `answers SHA-512-256`() {
        assertThat(responseTo("SHA-512-256"), equalTo(rfc7616Response("SHA-512/256", session = false)))
    }

    @Test
    fun `answers MD5-sess with the session HA1`() {
        assertThat(responseTo("MD5-sess"), equalTo(rfc7616Response("MD5", session = true)))
    }

    @Test
    fun `answers SHA-256-sess with the session HA1`() {
        assertThat(responseTo("SHA-256-sess"), equalTo(rfc7616Response("SHA-256", session = true)))
    }

    @Test
    fun `answers SHA-512-256-sess with the session HA1`() {
        assertThat(responseTo("SHA-512-256-sess"), equalTo(rfc7616Response("SHA-512/256", session = true)))
    }

    @Test
    fun `refuses an algorithm RFC 7616 does not define`() {
        assertThat({ responseTo("SHA-1") }, throws<IllegalArgumentException>(has(Throwable::message, equalTo("SHA-1 is not an RFC 7616 algorithm"))))
    }

    private fun responseTo(algorithm: String): String {
        val challenge = DigestChallenge.parse(
            """Digest realm="$realm", qop="auth, auth-int", algorithm=$algorithm, nonce="$nonce", opaque="FQhe/qaU925kfnzjCev0ciny7QMkPqMAFRtzCUYo5tdS""""
        )!!

        val authorized = DigestAuthReceiver({ Nonce(cnonce) }, Standard)
            .authorizeRequest(Request(GET, "/dir/index.html"), challenge, credentials)

        return DigestCredential.fromHeader(authorized.header("Authorization")!!)!!.response
    }

    private fun rfc7616Response(hash: String, session: Boolean): String {
        fun h(value: String) = Hex.hex(MessageDigest.getInstance(hash).digest(value.toByteArray(ISO_8859_1)))

        val userHash = h("${credentials.user}:$realm:${credentials.password}")
        val ha1 = if (session) h("$userHash:$nonce:$cnonce") else userHash
        val ha2 = h("GET:/dir/index.html")
        return h("$ha1:$nonce:00000001:$cnonce:auth:$ha2")
    }
}
