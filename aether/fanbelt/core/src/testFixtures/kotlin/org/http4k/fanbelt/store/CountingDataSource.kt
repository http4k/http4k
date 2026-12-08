package org.http4k.fanbelt.store

import java.sql.Connection
import java.util.concurrent.atomic.AtomicInteger
import javax.sql.DataSource

/**
 * A data source that counts the connections it opens.
 */
class CountingDataSource(private val real: DataSource) : DataSource by real {
    private val count = AtomicInteger()

    val opened: Int get() = count.get()

    override fun getConnection(): Connection = real.connection.also { count.incrementAndGet() }

    override fun getConnection(username: String?, password: String?): Connection = real.getConnection(username, password).also { count.incrementAndGet() }
}
