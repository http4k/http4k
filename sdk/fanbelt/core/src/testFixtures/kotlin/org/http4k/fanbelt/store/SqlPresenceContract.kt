package org.http4k.fanbelt.store

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.fanbelt.bus.Topic
import org.http4k.fanbelt.presence.PresenceBackend
import org.http4k.fanbelt.presence.PresenceBackendContract
import org.http4k.fanbelt.tenancy.TenantId
import org.junit.jupiter.api.Test
import java.time.Instant
import javax.sql.DataSource

/**
 * What presence in a SQL database promises, beyond any presence: it reads on few connections, and a storage read that asks for it uses one.
 */
abstract class SqlPresenceContract(private val sql: SqlTestDatabase) : PresenceBackendContract() {
    /**
     * A backend's storage and SQL presence, both over the data source.
     */
    abstract fun storageAndPresence(dataSource: DataSource, database: SqlDatabase): Pair<DocumentStorage, PresenceBackend>

    override fun backend() = storageAndPresence(sql.dataSource(), sql.database).second

    private val connections = CountingDataSource(sql.dataSource())
    private val tenant = TenantId.of("t-${System.nanoTime()}")

    @Test
    fun `a read that fetches SQL presence uses one connection`() {
        val (storage, presence) = storageAndPresence(connections, sql.database)
        val before = connections.opened

        storage.read { tenants ->
            tenants.tenantTables(tenant)<RowId, Note>(notes).count()
            presence.present(setOf(Topic.of("room")), Instant.now())
        }

        assertThat(connections.opened - before, equalTo(1))
    }

    @Test
    fun `several topics are read on one connection`() {
        val (storage, presence) = storageAndPresence(connections, sql.database)
        storage.read { tenants -> tenants.tenantTables(tenant)<RowId, Note>(notes).count() }
        presence.present(setOf(Topic.of("warm")), Instant.now()) // a library's first use of a database may open one more connection, for its metadata
        val before = connections.opened

        presence.present(setOf(Topic.of("room"), Topic.of("hall"), Topic.of("lobby")), Instant.now())

        assertThat(connections.opened - before, equalTo(1))
    }
}
