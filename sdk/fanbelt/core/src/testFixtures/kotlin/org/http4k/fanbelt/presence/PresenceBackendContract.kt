package org.http4k.fanbelt.presence

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import com.natpryce.hamkrest.hasElement
import org.http4k.fanbelt.bus.Topic
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant
import java.util.UUID

abstract class PresenceBackendContract {
    private var now = Instant.parse("2026-01-01T09:00:00Z")

    abstract fun backend(): PresenceBackend

    private val backend by lazy { backend().apply { start() } }
    private val ttl = Duration.ofSeconds(30)
    private val room = Topic.of("room-${UUID.randomUUID()}")
    private val hall = Topic.of("hall-${UUID.randomUUID()}")

    private fun connection(topic: Topic, who: String) = PresenceConnection(topic, ConnectionId.of(UUID.randomUUID()), PresenceMember.of(who))

    private fun PresenceBackend.join(connection: PresenceConnection) = join(listOf(connection), now + ttl)

    private fun valuesIn(topic: Topic) = backend.present(topic, now).mapKeys { (who, _) -> who.value }

    @AfterEach
    fun close() = backend.close()

    @Test
    fun `several topics can be read at once`() {
        backend.join(connection(room, "alex"))
        backend.join(connection(hall, "sam"))
        backend.set(hall, PresenceMember.of("sam"), "door", now)

        val present = backend.present(setOf(room, hall), now)

        assertThat(present, equalTo(mapOf(room to mapOf(PresenceMember.of("alex") to null), hall to mapOf(PresenceMember.of("sam") to "door"))))
    }

    @Test
    fun `a topic nobody is in reads as empty among several`() {
        backend.join(connection(room, "alex"))

        val present = backend.present(setOf(room, hall), now)

        assertThat(present, equalTo(mapOf(room to mapOf(PresenceMember.of("alex") to null), hall to emptyMap())))
    }

    @Test
    fun `a topic and a member can be as long as their value types allow`() {
        val topic = Topic.of("room-${UUID.randomUUID()}-" + "x".repeat(1000))
        val who = "a".repeat(1000)

        backend.join(connection(topic, who))

        assertThat(backend.present(topic, now).keys.map { it.value }, equalTo(listOf(who)))
    }

    @Test
    fun `joining again renews every connection's lease, in one call`() {
        val alex = connection(room, "alex")
        val sam = connection(room, "sam")
        val kim = connection(hall, "kim")
        listOf(alex, sam, kim).forEach { backend.join(it) }

        now += Duration.ofSeconds(20)
        backend.join(listOf(alex, sam, kim), now + ttl)
        now += Duration.ofSeconds(20)

        assertThat(backend.present(room, now).keys.map { it.value }.toSet(), equalTo(setOf("alex", "sam")))
        assertThat(backend.present(hall, now).keys.map { it.value }.toSet(), equalTo(setOf("kim")))
    }

    @Test
    fun `a sweep removes expired connections, naming only the topics that lost someone`() {
        val alex = connection(room, "alex")
        val kim = connection(hall, "kim")
        listOf(alex, kim).forEach { backend.join(it) }

        now += Duration.ofSeconds(20)
        backend.join(listOf(kim), now + ttl)
        now += Duration.ofSeconds(20)

        assertThat(backend.sweep(now), hasElement(room))
        assertThat(backend.sweep(now), !hasElement(hall))
        assertThat(backend.present(room, now), equalTo(emptyMap<PresenceMember, String?>()))
        assertThat(backend.present(hall, now).keys.map { it.value }.toSet(), equalTo(setOf("kim")))
    }

    @Test
    fun `leaving removes the connection straight away`() {
        val alex = connection(room, "alex")
        backend.join(alex)

        backend.leave(alex, now)

        assertThat(backend.present(room, now), equalTo(emptyMap<PresenceMember, String?>()))
    }

    @Test
    fun `a member carries one value, whichever of their connections is open`() {
        val alexHere = connection(room, "alex")
        val alexAgain = connection(room, "alex")
        val sam = connection(room, "sam")
        listOf(alexHere, sam).forEach { backend.join(it) }

        backend.set(room, alexHere.member, "B5", now)
        backend.join(alexAgain)
        backend.leave(alexHere, now)

        assertThat(valuesIn(room), equalTo(mapOf("alex" to "B5", "sam" to null)))
    }

    @Test
    fun `a member's value goes when they leave, and doesn't come back when they return`() {
        val alex = connection(room, "alex")
        backend.join(alex)
        backend.set(room, alex.member, "B5", now)

        backend.leave(alex, now)
        backend.join(connection(room, "alex"))

        assertThat(valuesIn(room), equalTo(mapOf("alex" to null)))
    }

    @Test
    fun `a member's value goes when their lease expires`() {
        val alex = connection(room, "alex")
        backend.join(alex)
        backend.set(room, alex.member, "B5", now)

        now += Duration.ofSeconds(40)
        backend.sweep(now)
        backend.join(connection(room, "alex"))

        assertThat(valuesIn(room), equalTo(mapOf("alex" to null)))
    }

    @Test
    fun `a value for someone who isn't here is ignored`() {
        backend.set(room, PresenceMember.of("ghost"), "B5", now)
        backend.join(connection(room, "ghost"))

        assertThat(valuesIn(room), equalTo(mapOf("ghost" to null)))
    }

    @Test
    fun `a value for someone here says it was stored`() {
        val alex = connection(room, "alex")
        backend.join(alex)

        assertThat(backend.set(room, alex.member, "B5", now), equalTo(true))
    }

    @Test
    fun `a value for someone who isn't here says it was refused`() {
        assertThat(backend.set(room, PresenceMember.of("ghost"), "B5", now), equalTo(false))
    }
}
