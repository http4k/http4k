package org.http4k.fanbelt.testing.example

import org.http4k.fanbelt.testing.visualisation.HtmlMarbles
import org.http4k.fanbelt.testing.visualisation.MarbleEvents
import org.http4k.testing.ApprovalTest
import org.http4k.testing.Approver
import org.http4k.testing.assertApproved
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.extension.RegisterExtension

@ExtendWith(ApprovalTest::class)
class GreetingMarblesTest {
    @RegisterExtension
    val marbles = MarbleEvents()

    private val driver = UiGreetingDriver(events = marbles)

    @Test
    fun `a greeting reaches everyone watching, and a blank one reaches no one`(approver: Approver) {
        val ann = driver.visitor("ann")
        val bob = driver.visitor("bob")
        listOf(ann, bob).forEach { it.watches() }
        listOf("ann", "bob").forEach { marbles.alias(PersonName.of(it), it) }

        marbles.record {
            ann.says("hello")
            bob.says("   ")
        }

        approver.assertApproved(HtmlMarbles.render("A greeting reaches everyone watching, and a blank one reaches no one", marbles.timeline()).content)
    }
}
