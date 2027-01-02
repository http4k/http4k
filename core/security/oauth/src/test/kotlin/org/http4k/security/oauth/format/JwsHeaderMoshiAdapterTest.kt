package org.http4k.security.oauth.format

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.core.ContentType.Companion.APPLICATION_JSON
import org.http4k.security.JwsHeader
import org.http4k.testing.Approver
import org.http4k.testing.JsonApprovalTest
import org.http4k.testing.assertApproved
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(JsonApprovalTest::class)
class JwsHeaderMoshiAdapterTest {

    private val marshaller = OAuthMoshi

    @Test
    fun `header with every field populated survives a JSON round trip`(approver: Approver) {
        val header = JwsHeader(alg = "ES256", typ = "client-authentication+jwt", kid = "key-1", x5tS256 = "thumbprint")

        val json = marshaller.asFormatString(header)

        approver.assertApproved(json, APPLICATION_JSON)
        assertThat(marshaller.asA<JwsHeader>(json), equalTo(header))
    }
}
