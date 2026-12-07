package org.http4k.fanbelt.testing

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import com.natpryce.hamkrest.has
import com.natpryce.hamkrest.throws
import dev.forkhandles.values.NonBlankStringValueFactory
import dev.forkhandles.values.StringValue
import org.http4k.fanbelt.feature.Changes
import org.http4k.fanbelt.feature.Denied
import org.http4k.fanbelt.feature.Feature
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.store.Identified
import org.http4k.fanbelt.store.Table
import org.http4k.fanbelt.store.TableName
import org.http4k.fanbelt.store.invoke
import org.http4k.fanbelt.store.memory.InMemoryDocumentStorage
import org.http4k.fanbelt.tenancy.PlainTenancy
import org.http4k.fanbelt.tenancy.Tenancy
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.fanbelt.testing.infrastructure.InMemoryCluster
import org.http4k.fanbelt.testing.infrastructure.TestRuntime
import org.junit.jupiter.api.Test

class GivenStorageTest {
    private class PinId private constructor(value: String) : StringValue(value) {
        companion object : NonBlankStringValueFactory<PinId>(::PinId)
    }

    private data class Pin(override val id: PinId) : Identified<PinId>

    private object Board : Feature<Table<PinId, Pin>, Unit>({ tables -> tables(PINS) }) {
        val pin by operation { pins, _, id: String ->
            pins.insert(Pin(PinId.of(id)))
            Changes.none()
        }
    }

    private object Boards : Tenancy<Table<PinId, Pin>, Unit>(Board) {
        val start by creating { pins, _, first: String ->
            pins.insert(Pin(PinId.of(first)))
            Changes.none()
        }

        val refused by creating { _, _, _: Unit -> Denied }
    }

    private val storage = InMemoryDocumentStorage()

    private fun pins() = storage.read { it.tenantTables(TenantId.of("acme"))<PinId, Pin>(PINS).page().items }

    @Test
    fun `a test tenant keeps its rows in the storage it's given`() {
        val tenant = TestTenant { storage }

        tenant.execute(Board.pin, "p1")

        assertThat(pins(), equalTo(listOf(Pin(PinId.of("p1")))))
    }

    @Test
    fun `a test tenant's rows can be read straight from its tables`() {
        val tenant = TestTenant()

        tenant.execute(Board.pin, "p1")

        assertThat(tenant.tables { it<PinId, Pin>(PINS).page().items }, equalTo(listOf(Pin(PinId.of("p1")))))
    }

    @Test
    fun `a test tenant is created by the app's creation, when it names one`() {
        val tenant = TestTenant(TestRuntime(), Boards.start, "p1")

        assertThat(tenant.tables { it<PinId, Pin>(PINS).page().items }, equalTo(listOf(Pin(PinId.of("p1")))))
    }

    @Test
    fun `a test tenant whose creation refuses is a mistake in the test`() {
        assertThat({ TestTenant(TestRuntime(), Boards.refused, Unit) }, throws(has(IllegalStateException::message, equalTo("acme wasn't created: Denied"))))
    }

    @Test
    fun `a cluster's nodes keep their rows in the storage it's given`() {
        val cluster = InMemoryCluster { storage }

        val infra = cluster.node()(cluster.runtime).apply { start() }
        infra.create(PlainTenancy.create, TenantId.of("acme"))

        infra.scope(TenantId.of("acme")).execute(Board.pin, "p1")

        assertThat(pins(), equalTo(listOf(Pin(PinId.of("p1")))))
    }
}

private val PINS = TableName.of("pins")
