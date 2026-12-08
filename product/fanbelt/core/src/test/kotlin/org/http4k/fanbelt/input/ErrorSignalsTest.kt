package org.http4k.fanbelt.input

import org.http4k.core.Method.POST
import org.http4k.core.Request
import org.http4k.fanbelt.feature.Rejected
import org.http4k.testing.ApprovalTest
import org.http4k.testing.Approver
import org.http4k.testing.assertApproved
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(ApprovalTest::class)
class ErrorSignalsTest {
    @Test
    fun `a rejection clears the errors it no longer shows`(approver: Approver) {
        val showingTitle = Request(POST, "/lots").body("""{"errors":{"title":"A title is needed"}}""")

        approver.assertApproved(ErrorSignals().rejected(showingTitle, Rejected(FieldName.of("amount"), "Bid more")).bodyString())
    }
}
