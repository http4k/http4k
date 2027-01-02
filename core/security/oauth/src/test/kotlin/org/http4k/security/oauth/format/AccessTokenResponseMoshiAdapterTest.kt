package org.http4k.security.oauth.format

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.core.ContentType.Companion.APPLICATION_JSON
import org.http4k.security.AccessTokenResponse
import org.http4k.testing.Approver
import org.http4k.testing.JsonApprovalTest
import org.http4k.testing.assertApproved
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(JsonApprovalTest::class)
class AccessTokenResponseMoshiAdapterTest {

    private val marshaller = OAuthMoshi

    @Test
    fun `response with every field populated survives a JSON round trip`(approver: Approver) {
        val response = AccessTokenResponse(
            access_token = "my_token",
            token_type = "special",
            expires_in = 1337,
            id_token = "my_id",
            scope = "full",
            refresh_token = "i_am_refreshed"
        )

        val json = marshaller.asFormatString(response)

        approver.assertApproved(json, APPLICATION_JSON)
        assertThat(marshaller.asA<AccessTokenResponse>(json), equalTo(response))
    }

    @Test
    fun `explicit nulls are treated as missing`() {
        val json = """{
            "access_token":"my_token",
            "token_type":null,
            "expires_in":null,
            "id_token":null,
            "scope":null,
            "refresh_token":null
        }"""

        assertThat(marshaller.asA(json), equalTo(AccessTokenResponse(access_token = "my_token")))
    }
}
