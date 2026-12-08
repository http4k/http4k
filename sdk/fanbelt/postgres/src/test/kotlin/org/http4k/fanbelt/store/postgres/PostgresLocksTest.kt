package org.http4k.fanbelt.store.postgres

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.events.Event
import org.http4k.fanbelt.store.LockReleaseFailed
import org.http4k.fanbelt.store.LockSessionReopened
import org.http4k.fanbelt.store.LocksContract
import org.junit.jupiter.api.Test
import java.sql.Connection
import java.sql.DriverManager
import java.util.concurrent.CopyOnWriteArrayList

class PostgresLocksTest : LocksContract() {
    override val locks = PostgresLocks({ DriverManager.getConnection(postgresUrl) }, {})
    override val elsewhere = PostgresLocks({ DriverManager.getConnection(postgresUrl) }, {})

    private val opened = CopyOnWriteArrayList<Connection>()
    private val reported = CopyOnWriteArrayList<Event>()
    private val counted = PostgresLocks({ DriverManager.getConnection(postgresUrl).also { opened += it } }, { reported += it })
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
        assertThat(reported.map { it::class }, equalTo(listOf(LockSessionReopened::class)))
    }

    @Test
    fun `a lock whose release fails is reported, naming the lock`() {
        var reachable = true
        val unreachable = PostgresLocks({ check(reachable) { "database unreachable" }; DriverManager.getConnection(postgresUrl).also { opened += it } }, { reported += it })

        unreachable("$prefix/lost") {
            terminate(opened.single())
            reachable = false
        }

        assertThat(reported.map { (it as LockReleaseFailed).name to it.cause.message }, equalTo(listOf("$prefix/lost" to "database unreachable")))
    }

    private fun terminate(connection: Connection) {
        val pid = connection.createStatement().use { it.executeQuery("select pg_backend_pid()").use { rows -> rows.next(); rows.getInt(1) } }
        DriverManager.getConnection(postgresUrl).use { admin ->
            admin.prepareStatement("select pg_terminate_backend(?)").use { it.setInt(1, pid); it.executeQuery().close() }
        }
    }
}
