package org.http4k.fanbelt.store.exposed

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.containsSubstring
import com.natpryce.hamkrest.equalTo
import com.natpryce.hamkrest.has
import com.natpryce.hamkrest.present
import com.natpryce.hamkrest.throws
import org.http4k.fanbelt.store.CountingDataSource
import org.http4k.fanbelt.store.postgres.PostgresDatabase
import org.http4k.fanbelt.store.postgres.postgresUrl
import org.http4k.fanbelt.store.recordTenant
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.format.Moshi
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.junit.jupiter.api.Test
import org.postgresql.ds.PGSimpleDataSource

class JoinedTransactionTest {
    private val acme = TenantId.of("joined-${System.nanoTime()}")
    private val connections = CountingDataSource(PGSimpleDataSource().apply { setURL(postgresUrl) })
    private val db = Database.connect(connections)
    private val storage = ExposedDocumentStorage(db, Moshi, PostgresDatabase(), {}).apply { recordTenant(acme) }

    @Test
    fun `an Exposed transaction inside a write joins it, opens no connection, and rolls back with it`() {
        val before = connections.opened

        assertThat({ storage.write { transaction(db) { enter("undone") }; error("the write fails") } }, throws<IllegalStateException>())
        storage.write { transaction(db) { enter("kept") } }

        assertThat(connections.opened - before, equalTo(2))
        assertThat(entries(), equalTo(listOf("kept")))
    }

    @Test
    fun `an Exposed transaction inside a read is read-only`() {
        assertThat({ storage.read { transaction(db) { enter("refused") } } }, throws(has(Throwable::message, present(containsSubstring("read-only")))))

        assertThat(entries(), equalTo(emptyList()))
    }

    private fun enter(entry: String) = Ledger.insert {
        it[Ledger.tenant] = acme.value
        it[Ledger.entry] = entry
    }

    private fun entries() = transaction(db) { Ledger.selectAll().where { Ledger.tenant eq acme.value }.map { it[Ledger.entry] } }

    private object Ledger : Table("ledger") {
        val tenant = varchar("tenant", 100)
        val entry = varchar("entry", 100)
    }
}
