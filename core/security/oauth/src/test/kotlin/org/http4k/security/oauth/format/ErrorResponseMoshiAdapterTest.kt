package org.http4k.security.oauth.format

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import com.squareup.moshi.JsonDataException
import org.http4k.core.ContentType.Companion.APPLICATION_JSON
import org.http4k.security.oauth.server.ErrorResponse
import org.http4k.testing.Approver
import org.http4k.testing.JsonApprovalTest
import org.http4k.testing.assertApproved
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(JsonApprovalTest::class)
class ErrorResponseMoshiAdapterTest {

    @Test
    fun `error with every field populated survives a JSON round trip`(approver: Approver) {
        val error = ErrorResponse("invalid_request", "a description", "https://example.com/error")

        val json = OAuthMoshi.asFormatString(error)

        approver.assertApproved(json, APPLICATION_JSON)
        assertThat(OAuthMoshi.asA<ErrorResponse>(json), equalTo(error))
    }

    @Test
    fun `explicit nulls are treated as missing`() {
        val json = """{"error":"invalid_request","error_description":"a description","error_uri":null}"""

        assertThat(
            OAuthMoshi.asA<ErrorResponse>(json),
            equalTo(ErrorResponse("invalid_request", "a description", null))
        )
    }

    @Test
    fun `unknown fields are ignored`() {
        val json = """{"error":"invalid_request","error_description":"a description","unknown":"value"}"""

        assertThat(
            OAuthMoshi.asA<ErrorResponse>(json),
            equalTo(ErrorResponse("invalid_request", "a description", null))
        )
    }

    @Test
    fun `a missing error is rejected`() {
        assertThrows<JsonDataException> { OAuthMoshi.asA<ErrorResponse>("""{"error_description":"a description"}""") }
    }

    @Test
    fun `a missing error_description is rejected`() {
        assertThrows<JsonDataException> { OAuthMoshi.asA<ErrorResponse>("""{"error":"invalid_request"}""") }
    }
}
