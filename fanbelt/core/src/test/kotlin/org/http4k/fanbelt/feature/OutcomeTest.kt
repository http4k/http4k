package org.http4k.fanbelt.feature

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.fanbelt.acme
import org.http4k.fanbelt.companies
import org.http4k.fanbelt.feature.Denied
import org.http4k.fanbelt.feature.Hidden
import org.http4k.fanbelt.feature.Rejected
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.input.FieldName
import org.http4k.fanbelt.store.Identified
import org.http4k.fanbelt.store.RowId
import org.http4k.fanbelt.store.Table
import org.http4k.fanbelt.store.TableName
import org.http4k.fanbelt.store.invoke
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.fanbelt.testing.infrastructure.TestScheduler
import org.junit.jupiter.api.Test
import java.time.Instant

class OutcomeTest {
    private data class Bid(override val id: RowId, val bidder: String, val amount: Int) : Identified<RowId>

    private object Auction : Feature<Table<RowId, Bid>, String>({ tables -> tables(TableName.of("bids")) }) {
        val bid by operation { bids, bidder, amount: Int ->
            val highest = bids.page().maxOfOrNull { it.amount } ?: 100
            bids.insert(Bid(RowId.of("${bids.page().items.size}"), bidder, amount))
            if (bidder == "seller") return@operation Denied
            if (bidder == "stranger") return@operation Hidden
            if (amount <= highest) return@operation Rejected(FieldName.of("amount"), "You were outbid: the current bid is $highest")
            Changes.none()
        }

        val amounts by state { bids -> bids.page().map { it.amount } }
    }

    private val infra = AppInfra(AppRuntime(scheduler = TestScheduler())).apply { start() }.also { companies(it, acme) }
    private val scope = infra.scope(acme)

    private fun bids() = scope.read(Auction.amounts)

    @Test
    fun `changes accept the operation`() {
        assertThat(scope.execute(Auction.bid, "ann", 110), equalTo(Changes.none()))
        assertThat(bids(), equalTo(listOf(110)))
    }

    @Test
    fun `rejected explains itself on a field, and rolls back what was written before it`() {
        assertThat(scope.execute(Auction.bid, "ann", 90), equalTo(Rejected(mapOf(FieldName.of("amount") to "You were outbid: the current bid is 100"))))
        assertThat(bids(), equalTo(emptyList<Int>()))
    }

    @Test
    fun `denied and hidden refuse without a reason, and roll back what was written before them`() {
        assertThat(scope.execute(Auction.bid, "seller", 500), equalTo(Denied))
        assertThat(scope.execute(Auction.bid, "stranger", 500), equalTo(Hidden))
        assertThat(bids(), equalTo(emptyList<Int>()))
    }

    @Test
    fun `a write to a tenant that doesn't exist is hidden, as the tenant is`() {
        assertThat(infra.scope(TenantId.of("ghost")).execute(Auction.bid, "ann", 110), equalTo(Hidden))
    }
}
