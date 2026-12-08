package org.http4k.fanbelt.store

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.events.Event
import org.http4k.events.Events
import org.junit.jupiter.api.Test
import java.sql.Connection
import java.util.concurrent.CopyOnWriteArrayList

/**
 * [LocksContract] for locks held on a SQL session, plus how that session is shared and opened again.
 */
abstract class SessionLocksContract : LocksContract() {
    abstract fun sessionLocks(connect: () -> Connection, events: Events): SessionLocks
    abstract fun connect(): Connection
    abstract fun terminate(connection: Connection)

    override val locks by lazy { sessionLocks(::connect) {} }
    override val elsewhere by lazy { sessionLocks(::connect) {} }

    private val opened = CopyOnWriteArrayList<Connection>()
    private val reported = CopyOnWriteArrayList<Event>()
    private val counted by lazy { sessionLocks({ connect().also { opened += it } }) { reported += it } }
    protected val prefix = "held/${System.nanoTime()}"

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
        val unreachable = sessionLocks({ check(reachable) { "database unreachable" }; connect().also { opened += it } }) { reported += it }

        unreachable("$prefix/lost") {
            terminate(opened.single())
            reachable = false
        }

        assertThat(reported.map { (it as LockReleaseFailed).name to it.cause.message }, equalTo(listOf("$prefix/lost" to "database unreachable")))
    }
}
