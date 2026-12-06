package org.http4k.fanbelt.store.mysql

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.fanbelt.store.LocksContract
import org.junit.jupiter.api.Test
import java.sql.Connection
import java.sql.DriverManager
import java.util.concurrent.CopyOnWriteArrayList

class MySqlLocksTest : LocksContract() {
    override val locks = MySqlLocks { DriverManager.getConnection(mysqlUrl) }
    override val elsewhere = MySqlLocks { DriverManager.getConnection(mysqlUrl) }

    private val opened = CopyOnWriteArrayList<Connection>()
    private val counted = MySqlLocks { DriverManager.getConnection(mysqlUrl).also { opened += it } }
    private val prefix = "held/${System.nanoTime()}"

    @Test
    fun `a node holds all its locks on one connection, so held locks don't use up the pool`() {
        counted("$prefix/1") { counted("$prefix/2") { counted("$prefix/3") {} } }

        assertThat(opened.size, equalTo(1))
    }

    @Test
    fun `a lock connection that drops is opened again, so locks can still be taken`() {
        counted("$prefix/before") {}
        terminate(opened.single())

        val after = counted("$prefix/after") {}

        assertThat(after to opened.size, equalTo(true to 2))
    }

    @Test
    fun `a lock name longer than MySQL allows still locks`() {
        val long = "$prefix/" + "x".repeat(200)

        val skipped = mutableListOf<Boolean>()
        locks(long) { skipped += !elsewhere(long) {} }

        assertThat(skipped, equalTo(listOf(true)))
    }

    private fun terminate(connection: Connection) {
        val id = connection.createStatement().use { it.executeQuery("select connection_id()").use { rows -> rows.next(); rows.getLong(1) } }
        DriverManager.getConnection(mysqlUrl).use { admin -> admin.createStatement().use { it.execute("kill $id") } }
    }
}
