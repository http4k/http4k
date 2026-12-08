package org.http4k.fanbelt.store.mysql

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.events.Events
import org.http4k.fanbelt.store.SessionLocksContract
import org.junit.jupiter.api.Test
import java.sql.Connection
import java.sql.DriverManager

class MySqlLocksTest : SessionLocksContract() {
    override fun sessionLocks(connect: () -> Connection, events: Events) = MySqlLocks(connect, events)

    override fun connect(): Connection = DriverManager.getConnection(mysqlUrl)

    override fun terminate(connection: Connection) {
        val id = connection.createStatement().use { it.executeQuery("select connection_id()").use { rows -> rows.next(); rows.getLong(1) } }
        connect().use { admin -> admin.createStatement().use { it.execute("kill $id") } }
    }

    @Test
    fun `a lock name longer than MySQL allows still locks`() {
        val long = "$prefix/" + "x".repeat(200)

        val skipped = mutableListOf<Boolean>()
        locks(long) { skipped += !elsewhere(long) {} }

        assertThat(skipped, equalTo(listOf(true)))
    }
}
