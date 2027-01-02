package org.http4k.security.oauth.format

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.core.ContentType.Companion.APPLICATION_JSON
import org.http4k.core.Uri
import org.http4k.security.oauth.client.TokenRequest
import org.http4k.testing.Approver
import org.http4k.testing.JsonApprovalTest
import org.http4k.testing.assertApproved
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(JsonApprovalTest::class)
class TokenRequestMoshiAdatperTest {

    private val marshaller = OAuthMoshi

    @Test
    fun `request with every field populated survives a JSON round trip`(approver: Approver) {
        val request = TokenRequest(
            grant_type = "authorization_code",
            refresh_token = "i_am_refreshed",
            client_id = "special_client",
            code = "give_me_the_code",
            redirect_uri = Uri.of("https://auth.com")
        )

        val json = marshaller.asFormatString(request)

        approver.assertApproved(json, APPLICATION_JSON)
        assertThat(marshaller.asA<TokenRequest>(json), equalTo(request))
    }

    @Test
    fun `explicit nulls are treated as missing`() {
        val json = """{
            "grant_type":"authorization_code",
            "refresh_token":null,
            "client_id":null,
            "code":null,
            "redirect_uri":null
        }"""

        assertThat(
            marshaller.asA(json), equalTo(
                TokenRequest(
                    grant_type = "authorization_code",
                    refresh_token = null,
                    client_id = null,
                    code = null,
                    redirect_uri = null
                )
            )
        )
    }
}
