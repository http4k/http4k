package org.http4k.datastar

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.junit.jupiter.api.Test

class ScriptStringTest {
    @Test
    fun `a string becomes a quoted script string`() {
        assertThat("lots/7".asScriptString(), equalTo("\"lots/7\""))
    }

    @Test
    fun `a script string can't break out of its quotes or its script`() {
        assertThat(
            "x\\\"); alert(1); (\"</script><script>alert(2)\n\r".asScriptString(),
            equalTo("\"x\\\\\\\"); alert(1); (\\\"<\\/script><script>alert(2)\\n\\r\"")
        )
    }
}
