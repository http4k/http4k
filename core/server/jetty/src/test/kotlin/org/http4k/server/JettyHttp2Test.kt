package org.http4k.server

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status
import org.http4k.util.PortBasedTest
import org.junit.jupiter.api.Test
import java.io.File
import java.net.Socket
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpClient.Version.HTTP_2
import java.net.http.HttpRequest
import java.net.http.HttpResponse.BodyHandlers
import java.security.cert.X509Certificate
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLEngine
import javax.net.ssl.X509ExtendedTrustManager

class JettyHttp2Test : PortBasedTest {

    @Test
    fun `can configure http2`() {
        val server = { _: Request -> Response(Status.OK) }.asServer(
            Jetty(
                0,
                http2(
                    0,
                    File("src/test/resources/keystore.jks").absolutePath,
                    "password"
                )
            )
        )
        server.start().stop()
    }

    @Test
    fun `serves http2 over the JDK's TLS`() {
        val jetty = Jetty(0, http2(0, File("src/test/resources/keystore.jks").absolutePath, "password"))
        val server = { _: Request -> Response(Status.OK).body("hello") }.asServer(jetty).start()

        try {
            val response = HttpClient.newBuilder()
                .version(HTTP_2)
                .sslContext(trustingEverything())
                .build()
                .send(HttpRequest.newBuilder(URI("https://localhost:${server.port()}")).build(), BodyHandlers.ofString())

            assertThat(response.version(), equalTo(HTTP_2))
            assertThat(response.body(), equalTo("hello"))
        } finally {
            server.stop()
        }
    }
}

private fun trustingEverything() = SSLContext.getInstance("TLS").apply {
    init(null, arrayOf(object : X509ExtendedTrustManager() {
        override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) {}
        override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {}
        override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String, socket: Socket) {}
        override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String, socket: Socket) {}
        override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String, engine: SSLEngine) {}
        override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String, engine: SSLEngine) {}
        override fun getAcceptedIssuers() = arrayOf<X509Certificate>()
    }), null)
}
