package org.http4k.fanbelt.input

import org.http4k.core.ContentType.Companion.APPLICATION_JSON
import org.http4k.testing.Approver
import org.http4k.testing.JsonApprovalTest
import org.http4k.testing.assertApproved
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(JsonApprovalTest::class)
class DeclaredSignalsTest {
    private data class Form(val title: String = "", val quantity: Int = 1, val urgent: Boolean = false)

    @Test
    fun `every field is declared with its default and its type, with an empty error each`(approver: Approver) {
        approver.assertApproved(DeclaredSignals(Form()).json(), APPLICATION_JSON)
    }

    @Test
    fun `a page without signals declares only an empty errors`(approver: Approver) {
        approver.assertApproved(DeclaredSignals(null).json(), APPLICATION_JSON)
    }

    @Test
    fun `what the page painted rides along`(approver: Approver) {
        approver.assertApproved(DeclaredSignals(null).json(mapOf("list" to "0123abcd")), APPLICATION_JSON)
    }
}
