package org.http4k.fanbelt.presence.exposed

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.fanbelt.bus.Topic
import org.http4k.fanbelt.presence.PresenceBackendContract
import org.http4k.fanbelt.store.exposed.ExposedBackend
import org.http4k.fanbelt.store.postgres.PostgresDatabase
import org.http4k.fanbelt.store.postgres.postgresUrl
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.junit.jupiter.api.Test
import org.postgresql.ds.PGSimpleDataSource
import java.sql.DriverManager
import java.time.Instant
import java.util.concurrent.atomic.AtomicInteger

class ExposedPresenceBackendTest : PresenceBackendContract() {

    override fun backend() = ExposedBackend(PGSimpleDataSource().apply { setURL(postgresUrl) }, PostgresDatabase()).presence()

    @Test
    fun `several topics are read in one transaction`() {
        val connects = AtomicInteger()
        val db = Database.connect({ connects.incrementAndGet(); DriverManager.getConnection(postgresUrl) })
        transaction(db) { exec("select 1") } // Exposed's first use of a database opens an extra connection to read its metadata
        val before = connects.get()

        ExposedPresenceBackend(db).present(setOf(Topic.of("room"), Topic.of("hall"), Topic.of("lobby")), Instant.now())

        assertThat(connects.get() - before, equalTo(1))
    }
}
