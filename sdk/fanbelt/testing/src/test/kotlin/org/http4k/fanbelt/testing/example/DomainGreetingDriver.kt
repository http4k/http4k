package org.http4k.fanbelt.testing.example

import org.http4k.fanbelt.bus.Subscription
import org.http4k.fanbelt.tenancy.PlainTenancy
import org.http4k.fanbelt.testing.TestTenant

class DomainGreetingDriver : GreetingDriver {
    private val tenant = TestTenant().apply { given(PlainTenancy.create) }

    override fun visitor(name: String): Visitor = object : Visitor {
        private val me = PersonName.of(name)
        private var here: Subscription? = null

        override fun watches() {
            here = here ?: tenant.open(GreetingFeature.arrive, me)
            sees()
        }

        override fun leaves() {
            here?.close()
            here = null
        }

        override fun watchers() = tenant.read(GreetingFeature.watching).keys.map { it.value }.toSet()

        override fun says(text: String) = tenant.execute(GreetingFeature.say, me, text)

        override fun clears() = tenant.execute(GreetingFeature.clear, me, Unit)

        override fun sees() = tenant.read(GreetingFeature.greeting)?.text
    }
}

class GreetingDomainTest : GreetingContract {
    override val driver = DomainGreetingDriver()
}
