package org.http4k.security.oauth.format

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.core.ContentType.Companion.APPLICATION_JSON
import org.http4k.core.Uri
import org.http4k.security.JwtClaims
import org.http4k.testing.Approver
import org.http4k.testing.JsonApprovalTest
import org.http4k.testing.assertApproved
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import java.time.Instant

@ExtendWith(JsonApprovalTest::class)
class JwtClaimsMoshiAdapterTest {

    private val marshaller = OAuthMoshi

    @Test
    fun `claims with every field populated survive a JSON round trip`(approver: Approver) {
        val claims = JwtClaims(
            iss = "my-client",
            sub = "my-client",
            aud = Uri.of("https://auth.example"),
            iat = Instant.parse("2027-01-02T10:00:00Z"),
            exp = Instant.parse("2027-01-02T10:01:00Z"),
            jti = "jwt-1",
        )

        val json = marshaller.asFormatString(claims)

        approver.assertApproved(json, APPLICATION_JSON)
        assertThat(marshaller.asA<JwtClaims>(json), equalTo(claims))
    }
}
