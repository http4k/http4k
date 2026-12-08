package org.http4k.fanbelt.store

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.containsSubstring
import com.natpryce.hamkrest.has
import com.natpryce.hamkrest.throws
import org.junit.jupiter.api.Test

class FieldNamesTest {
    private data class Odd(val `it's`: String, val `o'clock`: Tag, val n: Int)

    private val refused = throws(has("message", { e: IllegalArgumentException -> e.message.orEmpty() }, containsSubstring("without backticks")))

    @Test
    fun `a field whose name needs backticks can't be filtered, ranged or ordered on`() {
        assertThat({ Odd::`it's` eq "b" }, refused)
        assertThat({ Odd::`o'clock` / Tag::topic eq "c" }, refused)
        assertThat({ Odd::`it's` gt "a" }, refused)
        assertThat({ ascending(Odd::`it's`) }, refused)
    }

    @Test
    fun `a field named in any script can be filtered, ranged and ordered on`() {
        Named::größe eq "b"
        Named::名前 / Tag::topic eq "c"
        Named::größe gt "a"
        ascending(Named::größe)
    }
}
