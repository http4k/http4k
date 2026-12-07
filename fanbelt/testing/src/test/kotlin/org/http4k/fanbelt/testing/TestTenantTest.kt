package org.http4k.fanbelt.testing

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import com.natpryce.hamkrest.has
import com.natpryce.hamkrest.throws
import dev.forkhandles.values.StringValue
import dev.forkhandles.values.StringValueFactory
import org.http4k.fanbelt.bus.Topic
import org.http4k.fanbelt.feature.Allowed
import org.http4k.fanbelt.feature.Changes
import org.http4k.fanbelt.feature.Denied
import org.http4k.fanbelt.feature.Feature
import org.http4k.fanbelt.feature.Hidden
import org.http4k.fanbelt.feature.Rejected
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.input.FieldName
import org.http4k.fanbelt.state.StateContext
import org.http4k.fanbelt.store.Identified
import org.http4k.fanbelt.store.Table
import org.http4k.fanbelt.store.TableName
import org.http4k.fanbelt.store.invoke
import org.http4k.fanbelt.tenancy.PlainTenancy
import org.http4k.fanbelt.tenancy.Tenancy
import org.http4k.fanbelt.tenancy.Tenant
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.fanbelt.tenancy.invoke
import org.http4k.fanbelt.testing.infrastructure.TestRuntime
import org.junit.jupiter.api.Test
import java.time.Duration
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

class TestTenantTest {
    private val tenant = TestTenant().apply { given(PlainTenancy.create) }
    private val closesAt = tenant.runtime.clock.instant() + Duration.ofMinutes(10)

    @Test
    fun `a read that changes once its stale time has passed isn't a missed publish`() {
        val lot = Lot { ctx ->
            if (tenant.runtime.clock.instant() < closesAt) "open".also { ctx.stale(at = closesAt) } else "closed"
        }.lot
        with(tenant) {
            read(lot)

            tick(Duration.ofMinutes(11))

            assertThat(read(lot), equalTo("closed"))
        }
    }

    @Test
    fun `a read that changes before its stale time without a publish is still caught`() {
        val value = AtomicReference("open")
        val lot = Lot { ctx -> value.get().also { ctx.stale(at = closesAt) } }.lot
        with(tenant) {
            read(lot)

            value.set("closed")

            assertThat({ tick(Duration.ofMinutes(1)) }, throws<IllegalStateException>())
        }
    }

    @Test
    fun `a publish of a topic the state no longer reads doesn't excuse a change`() {
        val value = AtomicReference("open")
        val reads = AtomicReference(Topic.of("a"))
        val lot = Lot { ctx -> ctx.watch(reads.get()); value.get() }.lot
        val app = appWithAcme()
        with(TestTenant(app)) {
            read(lot)
            reads.set(Topic.of("b"))
            read(lot)

            value.set("closed")
            app.scope(acme).bus.publish(setOf(Topic.of("a")))

            assertThat({ settle() }, throws<IllegalStateException>())
        }
    }

    @Test
    fun `an operation that changes a read state without publishing fails, though the test never reads it again`() {
        val value = AtomicReference("open")
        val auction = Auction(value, publishes = false)
        with(tenant) {
            read(auction.lot)

            assertThat({ execute(auction.close, Unit) }, throws<IllegalStateException>())
        }
    }

    @Test
    fun `an operation that publishes what it changed passes, though the test never reads it again`() {
        val value = AtomicReference("open")
        val auction = Auction(value, publishes = true)
        with(tenant) {
            read(auction.lot)

            assertThat(execute(auction.close, Unit), equalTo(Verdict.Accepted))
        }
    }

    @Test
    fun `a given operation hands back its result`() {
        with(tenant) {
            assertThat(given(Cloakroom.hang, "scarf"), equalTo("ticket for scarf"))
        }
    }

    @Test
    fun `a given operation that is refused fails the step`() {
        with(tenant) {
            assertThat({ given(Cloakroom.hang, " ") }, throws<IllegalStateException>())
        }
    }

    @Test
    fun `a read straight after a published change made outside the kit sees it`() {
        val auction = Auction(AtomicReference("open"), publishes = true)
        val app = appWithAcme()
        with(TestTenant(app)) {
            read(auction.lot)

            app.scope(acme).execute(auction.close, Unit)

            assertThat(read(auction.lot), equalTo("closed"))
        }
    }

    @Test
    fun `a test tenant attached to an app's infra acts in the tenant it names, and hears what the app publishes`() {
        val runtime = TestRuntime()
        val app = AppInfra(runtime).apply { start() }
        val globex = TenantId.of("globex")
        val auction = Auction(AtomicReference("open"), publishes = true)
        PlainTenancy.create(app, globex)
        val attached = TestTenant(app, globex)
        attached.read(auction.lot)

        app.scope(globex).execute(auction.close, Unit)

        assertThat(attached.tables { it.tenant }, equalTo(globex))
        assertThat(attached.read(auction.lot), equalTo("closed"))
    }

    @Test
    fun `a test tenant doesn't exist until a step creates it, and a given creation hands back the tenant`() {
        val fresh = TestTenant()

        assertThat(fresh.execute(Rail.hang, "scarf"), equalTo(Verdict.Hidden))
        assertThat(fresh.given(PlainTenancy.create), equalTo(Tenant(acme, fresh.runtime.clock.instant())))
        assertThat(fresh.execute(Rail.hang, "scarf"), equalTo(Verdict.Accepted))
    }

    @Test
    fun `a creation the app refuses is its verdict, and as a given it fails the step`() {
        val fresh = TestTenant()

        assertThat(fresh.create(Wardrobes.open, "ann", " "), equalTo(Verdict.Rejected("Hand over a coat")))
        assertThat({ fresh.given(Wardrobes.open, "ann", " ") }, throws<IllegalStateException>())
        assertThat(fresh.create(Wardrobes.open, "ann", "scarf"), equalTo(Verdict.Accepted))
    }

    @Test
    fun `a deletion removes the tenant, so the steps after it are hidden`() {
        tenant.execute(Rail.hang, "scarf")

        assertThat(tenant.delete(Wardrobes.close, "bob"), equalTo(Verdict.Denied))
        assertThat(tenant.delete(Wardrobes.close, "ann"), equalTo(Verdict.Accepted))
        assertThat(tenant.execute(Rail.hang, "coat"), equalTo(Verdict.Hidden))
    }

    @Test
    fun `a test tenant can't attach to an app whose scheduler it can't run`() {
        assertThat({ TestTenant(AppInfra(AppRuntime())) }, throws<IllegalStateException>())
    }

    @Test
    fun `inside the tenant, a feature's operations and states are called directly`() {
        val auction = Auction(AtomicReference("open"), publishes = true)

        with(tenant) {
            assertThat(read(auction.lot), equalTo("open"))
            assertThat(execute(auction.close, Unit), equalTo(Verdict.Accepted))
            assertThat(read(auction.lot), equalTo("closed"))
        }
    }

    @Test
    fun `inside the tenant, a rule is read for an actor and a key, or an actor alone`() {
        with(tenant) {
            assertThat(read(Door.opens, "bob", "vault"), equalTo(Hidden))
            assertThat(read(Door.opens, "bob", "hall"), equalTo(Allowed("hall")))
            assertThat(read(Door.staff, "ann"), equalTo(Allowed("ann")))
        }
    }

    @Test
    fun `a visit opened inside the tenant has arrived when it returns, and has left when it closes`() {
        val ann = OrderId.of("ann")

        with(tenant) {
            val visit = open(Lobby.arrive, ann)
            assertThat(read(Lobby.here).keys, equalTo(setOf(ann)))

            visit.close()
            assertThat(read(Lobby.here).keys, equalTo(emptySet()))
        }
    }

    private object Door : Feature<Unit, String>({}) {
        val opens by rule { _, who, room: String -> if (who == "ann" || room == "hall") Allowed(room) else Hidden }
        val staff by rule { _, who -> if (who == "ann") Allowed(who) else Denied }
    }

    private object Lobby : Feature<Unit, OrderId>({}) {
        val here by presence(OrderId)

        val standing by presence(OrderId, carrying = OrderId)
        val arrive by visit { scope, who -> scope.join(here, who) }
    }

    private object Cloakroom : Feature<Unit, Unit>({}) {
        val hang by operation { _, _, coat: String ->
            if (coat.isBlank()) Rejected(FieldName.of("coat"), "Hand over a coat") else Changes.of(emptySet(), "ticket for $coat")
        }
    }

    private object Rail : Feature<Table<CoatId, Coat>, Unit>({ it(COATS) }) {
        val hang by operation { coats, _, coat: String ->
            coats.insert(Coat(CoatId.of(coat)))
            Changes.none()
        }
    }

    private object Wardrobes : Tenancy<Unit, String>({}) {
        val open by creating { _, _, coat: String -> if (coat.isBlank()) Rejected(FieldName.of("coat"), "Hand over a coat") else Changes.none() }

        val close by deleting { _, who -> if (who == "ann") Allowed(Unit) else Denied }
    }

    private class Auction(value: AtomicReference<String>, publishes: Boolean) : Feature<Unit, Unit>({}) {
        val lot by derived { ctx -> ctx.watch(LOT); value.get() }
        val close by operation { _, _, _: Unit ->
            value.set("closed")
            if (publishes) Changes.of(LOT) else Changes.none()
        }
    }

    private class Lot(read: (StateContext<Unit>) -> String) : Feature<Unit, Unit>({}) {
        val lot by derived { ctx -> read(ctx) }
    }

    private companion object {
        val LOT = Topic.of("lot")
    }

    class OrderId private constructor(value: String) : StringValue(value) {
        companion object : StringValueFactory<OrderId>(::OrderId)
    }

    private class Payments : Feature<Unit, Unit>({}) {
        val charged = CopyOnWriteArrayList<String>()
        val charge by job(OrderId) { _, id -> charged += "order $id" }
        val checkout by operation { _, _, _: Unit -> Changes.of(charge.topic(OrderId.of("42"))) }
    }

    @Test
    fun `joining and carrying inside the tenant are seen straight after, and leaving is too`() {
        val ann = OrderId.of("ann")
        with(tenant) {
            val joined = join(Lobby.standing, ann)
            carry(Lobby.standing, ann, OrderId.of("by the bar"))
            assertThat(read(Lobby.standing), equalTo(mapOf(ann to OrderId.of("by the bar"))))

            joined.close()
            assertThat(read(Lobby.standing), equalTo(emptyMap()))
        }
    }

    private class FlakyPayments : Feature<Unit, Unit>({}) {
        val attempts = AtomicInteger()

        val charge by job(OrderId) { _, _ -> if (attempts.incrementAndGet() == 1) error("the provider is down") }

        val checkout by operation { _, _, _: Unit -> Changes.of(charge.topic(OrderId.of("42"))) }
    }

    @Test
    fun `a job that fails runs again once the tenant's clock passes its retry`() {
        val payments = FlakyPayments()
        tenant.runs(payments.charge)

        tenant.execute(payments.checkout, Unit)
        assertThat(payments.attempts.get(), equalTo(1))

        tenant.tick(Duration.ofSeconds(1))
        assertThat(payments.attempts.get(), equalTo(2))
    }

    @Test
    fun `a job the tenant runs has run by the time the operation that woke it returns`() {
        val payments = Payments()
        tenant.runs(payments.charge)

        with(tenant) {
            execute(payments.checkout, Unit)

            assertThat(payments.charged, equalTo(listOf("order 42")))
        }
    }
}

private val acme = TenantId.of("acme")

private fun appWithAcme() = AppInfra(TestRuntime()).apply { start() }.apply { PlainTenancy.create(this, acme) }

private class CoatId private constructor(value: String) : StringValue(value) {
    companion object : StringValueFactory<CoatId>(::CoatId)
}

private data class Coat(override val id: CoatId) : Identified<CoatId>

private val COATS = TableName.of("coats")
