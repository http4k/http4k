package org.http4k.core

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.core.UriTemplate.Companion.from
import org.junit.jupiter.api.Test

class UriTemplateTest {

    @Test
    fun encodesOnlyPathParamsWhichDontContainForwardSlashes() {
        val template = from("properties/{name}")

        assertThat(
            template.generate(pathParameters(pair("name", "a name with spaces"))),
            equalTo("properties/a%20name%20with%20spaces"))

        assertThat(
            template.generate(pathParameters(pair("name", "a/name/with/slashes"))),
            equalTo("properties/a/name/with/slashes"))
    }

    @Test
    fun supportsMultiplePathParams() {
        val template = from("properties/{id}/{name}")
        assertThat(template.matches("properties/123/bob"), equalTo(true))
        val parameters = template.extract("properties/123/bob")
        assertThat(parameters.getValue("id"), equalTo("123"))
        assertThat(parameters.getValue("name"), equalTo("bob"))
        assertThat(template.generate(pathParameters(pair("id", "123"), pair("name", "bob"))), equalTo("properties/123/bob"))
    }

    @Test
    fun doesNotCaptureEnd() {
        val template1 = from("path")
        assertThat(template1.matches("path/123"), equalTo(false))
        val template = from("path/{id}")
        assertThat(template.matches("path/123/someotherpath"), equalTo(false))
        assertThat(template.matches("path/123"), equalTo(true))
        assertThat(template.generate(pathParameters(pair("id", "123"))), equalTo("path/123"))
    }

    @Test
    fun supportsCustomRegex() {
        val template = from("path/{id:\\d}")
        assertThat(template.matches("path/foo"), equalTo(false))
        assertThat(template.matches("path/1"), equalTo(true))
        assertThat(template.extract("path/1").getValue("id"), equalTo("1"))
    }

    @Test
    fun canMatch() {
        assertThat(from("path/{id}").matches("path/foo"), equalTo(true))
        assertThat(from("/path/{id}").matches("/path/foo"), equalTo(true))
        assertThat(from("/path/{id}/").matches("/path/foo"), equalTo(true))
        assertThat(from("/path/{id}/").matches("path/foo"), equalTo(true))
        assertThat(from("path/{id}").matches("/path/foo"), equalTo(true))
    }

    @Test
    fun canExtractFromUri() {
        val template = from("path/{id}")
        assertThat(template.extract("path/foo").getValue("id"), equalTo("foo"))
    }

    @Test
    fun fallbackDoesNotWork() {
        val template = from("/b/c")
        assertThat(template.matches("/b/c/e/f"), equalTo(false))
    }

    @Test
    fun canExtractFromUri_withLeadingSlash() {
        val template = from("/{id:.+}/{id2:.+}")
        val extracted = template.extract("/foo/bar")
        assertThat(extracted.getValue("id"), equalTo("foo"))
        assertThat(extracted.getValue("id2"), equalTo("bar"))
    }

    @Test
    fun canExtractFromUri_withTrailingSlash() {
        val template = from("/{id:.+}/{id2:.+}/")
        val extracted = template.extract("/foo/bar/")
        assertThat(extracted.getValue("id"), equalTo("foo"))
        assertThat(extracted.getValue("id2"), equalTo("bar"))
        val extractedNoTrailing = template.extract("/foo/bar/")
        assertThat(extractedNoTrailing.getValue("id"), equalTo("foo"))
        assertThat(extractedNoTrailing.getValue("id2"), equalTo("bar"))
    }

    @Test
    fun canExtractFromUri_withMultipleSlashes() {
        val template = from("///{id:.+}/{id2:.+}///")
        val extracted = template.extract("/foo/bar/")
        assertThat(extracted.getValue("id"), equalTo("foo"))
        assertThat(extracted.getValue("id2"), equalTo("bar"))
    }

    @Test
    fun canExtractFromUriWithEncodedSpace() {
        val template = from("path/{id1}")
        assertThat(template.extract("path/foo%20bar").getValue("id1"), equalTo("foo bar"))
    }

    @Test
    fun canGenerateUri() {
        val template = from("path/{id}")
        assertThat(template.generate(pathParameters(pair("id", "foo"))), equalTo("path/foo"))
    }

    @Test
    fun doesNotDecodeSlashesWhenCapturing() {
        val extracted = from("path/{first}/{second}").extract("path/1%2F2/3")
        assertThat(extracted.getValue("first"), equalTo("1/2"))
        assertThat(extracted.getValue("second"), equalTo("3"))
    }

    @Test
    fun matchedValuesArePathDecoded() {
        val extracted = from("path/{band}").extract("path/Earth%2C%20Wind%20%26%20Fire")
        assertThat(extracted.getValue("band"), equalTo("Earth, Wind & Fire"))
    }

    @Test
    fun capturingPathVariableWithSlashes() {
        val template = from("/{anything:.*}")
        assertThat(template.matches("/foo/bar"), equalTo(true))
        assertThat(template.extract("/foo/bar").getValue("anything"), equalTo("foo/bar"))
    }

    @Test
    fun doesNotMatchPathWithSlashesForUnnamedVariable() {
        assertThat(from("/{:.*}").matches("/foo/bar"), equalTo(false))
        assertThat(from("/{something:.*}").matches("/foo/bar"), equalTo(true))
    }

    @Test
    fun doesNotMatchEmptyPathSegment() {
        assertThat(from("/foo/{bar:.*}").matches("/foo/bar"), equalTo(true))
        assertThat(from("/foo/{bar:.*}").matches("/foo"), equalTo(false))
    }

    @Test
    fun greedyQualifiersAreNotReplaced() {
        val patternWithGreedyQualifier = "[a-z]{3}"
        assertThat(from("/foo/{bar:$patternWithGreedyQualifier}").matches("/foo/abc"), equalTo(true))
    }

    @Test
    fun regexWithBraceQuantifierAndAlternation() {
        val compactUuid = "[a-fA-F0-9]{32}"
        val prettyUuid = "[a-fA-F0-9]{8}-[a-fA-F0-9]{4}-[a-fA-F0-9]{4}-[a-fA-F0-9]{4}-[a-fA-F0-9]{12}"
        val uuidRegex = "(?:$compactUuid|$prettyUuid)"
        assertThat(from("/api/v1/sample/{id:$uuidRegex}").matches("/api/v1/sample/abc123abcdef1234abcd1234ab123456"), equalTo(true))
        assertThat(from("/api/v1/sample/{id:$uuidRegex}").matches("/api/v1/sample/550e8400-e29b-41d4-a716-446655440000"), equalTo(true))
    }

    @Test
    fun regexWithBraceQuantifierAndAlternationExtract() {
        val compactUuid = "[a-fA-F0-9]{32}"
        val prettyUuid = "[a-fA-F0-9]{8}-[a-fA-F0-9]{4}-[a-fA-F0-9]{4}-[a-fA-F0-9]{4}-[a-fA-F0-9]{12}"
        val uuidRegex = "(?:$compactUuid|$prettyUuid)"
        val template = from("/api/v1/sample/{id:$uuidRegex}")
        assertThat(template.extract("/api/v1/sample/550e8400-e29b-41d4-a716-446655440000").getValue("id"), equalTo("550e8400-e29b-41d4-a716-446655440000"))
    }

    @Test
    fun regexWithCapturingGroupDoesNotShiftOtherParameters() {
        val template = from("/{type:(cat|dog)s?}/{id:(\\d+)(-\\d+)?}/{name}")
        assertThat(
            template.extract("/cats/12/felix"),
            equalTo(mapOf("type" to "cats", "id" to "12", "name" to "felix"))
        )
    }

    @Test
    fun regexWithAlternationExtractsWholeSegment() {
        val template = from("/pets/{id:\\d+|\\d+-\\d+}")
        assertThat(template.matches("/pets/12-34"), equalTo(true))
        assertThat(template.extract("/pets/12-34").getValue("id"), equalTo("12-34"))
    }

    @Test
    fun `emits supplementary-plane characters as UTF-8 percent-escapes`() {
        val mathematicalDoubleStruckSmallL = "x\uD835\uDD5Dy" // U+1D55D
        assertThat(
            from("security/{subject}").generate(mapOf("subject" to mathematicalDoubleStruckSmallL)),
            equalTo("security/x%F0%9D%95%9Dy")
        )
    }

    private fun pathParameters(vararg pairs: Pair<String, String>): Map<String, String> = mapOf(*pairs)

    private fun pair(v1: String, v2: String) = v1 to v2
}
