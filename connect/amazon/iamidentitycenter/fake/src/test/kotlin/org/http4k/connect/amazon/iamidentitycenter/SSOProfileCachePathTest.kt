package org.http4k.connect.amazon.iamidentitycenter

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.connect.amazon.core.model.AwsAccount
import org.http4k.connect.amazon.core.model.Region
import org.http4k.connect.amazon.iamidentitycenter.model.ClientName
import org.http4k.connect.amazon.iamidentitycenter.model.RoleName
import org.http4k.connect.amazon.iamidentitycenter.model.SSOProfile
import org.http4k.connect.amazon.iamidentitycenter.model.SSOSession
import org.http4k.connect.amazon.iamidentitycenter.model.cachedRegistrationPath
import org.http4k.core.Uri
import org.junit.jupiter.api.Test
import kotlin.io.path.Path

class SSOProfileCachePathTest {

    private val cacheDir = Path("cache")

    private fun profile(scopes: List<String>) = SSOProfile(
        AwsAccount.of("01234567891"),
        RoleName.of("hello"),
        Region.of("eu-west-2"),
        Uri.of("https://x.awsapps.com/start"),
        SSOSession.of("my-sso"),
        scopes
    )

    @Test
    fun `registration path matches the AWS CLI cache key`() {
        assertThat(
            profile(listOf("sso:account:access")).cachedRegistrationPath(cacheDir, ClientName.of("botocore")),
            equalTo(cacheDir.resolve("766ba6b1f434494049c1ff1a784bcef2e6d13180.json"))
        )
    }

    @Test
    fun `registration path differs when only the scopes differ`() {
        val clientName = ClientName.of("http4k-connect-client")

        assertThat(
            profile(listOf("sso:account:access")).cachedRegistrationPath(cacheDir, clientName) ==
                profile(listOf("codewhisperer:completions")).cachedRegistrationPath(cacheDir, clientName),
            equalTo(false)
        )
    }
}
