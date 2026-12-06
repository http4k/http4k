package org.http4k.fanbelt.store.jooq

import java.sql.Connection
import java.util.IdentityHashMap
import javax.sql.DataSource

/**
 * The connection a storage block on this thread runs on, for each data source, so SQL over the same data source joins its transaction.
 */
internal object HeldConnections {
    private val held = ThreadLocal.withInitial { IdentityHashMap<DataSource, Connection>() }

    fun <R> holding(dataSource: DataSource, connection: Connection, work: () -> R): R {
        val connections = held.get()
        val outer = connections.put(dataSource, connection)
        try {
            return work()
        } finally {
            if (outer == null) connections.remove(dataSource) else connections[dataSource] = outer
        }
    }

    operator fun get(dataSource: DataSource): Connection? = held.get()[dataSource]
}
