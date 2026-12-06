package org.http4k.fanbelt.store

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.fanbelt.bus.Topic
import org.http4k.fanbelt.presence.PresenceBackend
import org.http4k.fanbelt.presence.PresenceBackendContract
import org.http4k.fanbelt.store.postgres.postgresUrl
import org.http4k.fanbelt.tenancy.TenantId
import org.junit.jupiter.api.Test
import org.postgresql.ds.PGSimpleDataSource
import java.time.Instant
import javax.sql.DataSource

/**
 * What presence in a SQL database promises, beyond any presence: it reads on few connections, and a storage read that asks for it uses one.
 */
abstract class SqlPresenceContract : PresenceBackendContract() {
    /**
     * A backend's storage and SQL presence, both over the data source.
     */
    abstract fun storageAndPresence(dataSource: DataSource): Pair<DocumentStorage, PresenceBackend>

    override fun backend() = storageAndPresence(PGSimpleDataSource().apply { setURL(postgresUrl) }).second

    private val connections = CountingDataSource(PGSimpleDataSource().apply { setURL(postgresUrl) })
    private val tenant = TenantId.of("t-${System.nanoTime()}")

    @Test
    fun `a read that fetches SQL presence uses one connection`() {
        val (storage, presence) = storageAndPresence(connections)
        val before = connections.opened

        storage.read { tenants ->
            tenants.tables(tenant)<RowId, Note>(notes).count()
            presence.present(setOf(Topic.of("room")), Instant.now())
        }

        assertThat(connections.opened - before, equalTo(1))
    }

    @Test
    fun `several topics are read on one connection`() {
        val (storage, presence) = storageAndPresence(connections)
        storage.read { tenants -> tenants.tables(tenant)<RowId, Note>(notes).count() }
        presence.present(setOf(Topic.of("warm")), Instant.now()) // a library's first use of a database may open one more connection, for its metadata
        val before = connections.opened

        presence.present(setOf(Topic.of("room"), Topic.of("hall"), Topic.of("lobby")), Instant.now())

        assertThat(connections.opened - before, equalTo(1))
    }
}
