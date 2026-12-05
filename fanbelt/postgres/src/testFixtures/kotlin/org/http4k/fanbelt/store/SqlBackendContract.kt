package org.http4k.fanbelt.store

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.fanbelt.bus.Topic
import org.http4k.fanbelt.presence.PresenceBackend
import org.http4k.fanbelt.store.postgres.postgresUrl
import org.http4k.fanbelt.tenancy.TenantId
import org.junit.jupiter.api.Test
import org.postgresql.ds.PGSimpleDataSource
import java.time.Instant
import javax.sql.DataSource

/**
 * What a SQL database backend promises when its storage and its presence share a database.
 */
abstract class SqlBackendContract {
    /**
     * The backend's storage and SQL presence, both over the data source.
     */
    abstract fun backend(dataSource: DataSource): Pair<DocumentStorage, PresenceBackend>

    private val connections = CountingDataSource(PGSimpleDataSource().apply { setURL(postgresUrl) })

    @Test
    fun `a read that fetches SQL presence uses one connection`() {
        val (storage, presence) = backend(connections)
        val tenant = TenantId.of("t-${System.nanoTime()}")
        val before = connections.opened

        storage.read { tenants ->
            tenants.tables(tenant)<RowId, Note>(notes).count()
            presence.present(setOf(Topic.of("room")), Instant.now())
        }

        assertThat(connections.opened - before, equalTo(1))
    }
}
