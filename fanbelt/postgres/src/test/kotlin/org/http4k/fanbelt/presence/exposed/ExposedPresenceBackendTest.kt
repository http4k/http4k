package org.http4k.fanbelt.presence.exposed

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.fanbelt.bus.Topic
import org.http4k.fanbelt.presence.PresenceBackendContract
import org.http4k.fanbelt.store.postgres.postgresUrl
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.junit.jupiter.api.Test
import java.sql.DriverManager
import java.time.Instant
import java.util.concurrent.atomic.AtomicInteger

class ExposedPresenceBackendTest : PresenceBackendContract() {

    override fun backend(): ExposedPresenceBackend {
        val db = Database.connect(postgresUrl)
        transaction(db) { SchemaUtils.create(PresenceTable()) }
        return ExposedPresenceBackend(db)
    }

    @Test
    fun `several topics are read in one transaction`() {
        val connects = AtomicInteger()
        val db = Database.connect({ connects.incrementAndGet(); DriverManager.getConnection(postgresUrl) })
        transaction(db) { SchemaUtils.create(PresenceTable()) }
        val before = connects.get()

        ExposedPresenceBackend(db).present(setOf(Topic.of("room"), Topic.of("hall"), Topic.of("lobby")), Instant.now())

        assertThat(connects.get() - before, equalTo(1))
    }
}
