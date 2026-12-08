package org.http4k.fanbelt.presence.redis

import dev.forkhandles.values.NonBlankStringValueFactory
import dev.forkhandles.values.StringValue
import io.lettuce.core.Range
import io.lettuce.core.RedisClient
import io.lettuce.core.RedisFuture
import io.lettuce.core.ScoredValue
import io.lettuce.core.SetArgs
import io.lettuce.core.ZRange
import io.lettuce.core.api.StatefulRedisConnection
import io.lettuce.core.api.async.RedisAsyncCommands
import io.lettuce.core.api.sync.RedisCommands
import org.http4k.core.Uri
import org.http4k.fanbelt.bus.Topic
import org.http4k.fanbelt.presence.ConnectionId
import org.http4k.fanbelt.presence.PresenceBackend
import org.http4k.fanbelt.presence.PresenceConnection
import org.http4k.fanbelt.presence.PresenceMember
import org.http4k.fanbelt.redis.RedisSupplier
import java.time.Duration
import java.time.Instant
import java.util.concurrent.TimeUnit.MILLISECONDS

/**
 * Presence in Redis, shared by every node using it.
 */
class RedisPresenceBackend internal constructor(
    private val supplier: RedisSupplier,
    private val prefix: KeyPrefix,
    private val sweepWindow: Duration = SWEEP_WINDOW,
) : PresenceBackend {
    constructor(uri: Uri, prefix: KeyPrefix = KeyPrefix.default) : this(RedisSupplier.Owned(uri), prefix)

    constructor(client: RedisClient, prefix: KeyPrefix = KeyPrefix.default) : this(RedisSupplier.Borrowed(client), prefix)

    private lateinit var connection: StatefulRedisConnection<String, String>
    private lateinit var redis: RedisCommands<String, String>
    private lateinit var pipelined: RedisAsyncCommands<String, String>

    override fun start() {
        supplier.start()
        connection = supplier.client.connect().apply { timeout = WAIT }
        redis = connection.sync()
        pipelined = connection.async()
    }

    override fun join(connections: List<PresenceConnection>, expiresAt: Instant) {
        if (connections.isEmpty()) return
        val renewed = connections.groupBy { it.topic }.map { (topic, joined) ->
            pipelined.zadd(zset(topic), *joined.map { ScoredValue.just(expiresAt.toEpochMilli().toDouble(), PresenceEntry.of(it.id, it.member).value) }.toTypedArray())
        }
        val indexed = pipelined.sadd(index, *connections.map { it.topic.value }.distinct().toTypedArray())
        (renewed + indexed).forEach { it.waited() }
    }

    override fun leave(connection: PresenceConnection, now: Instant) {
        val removed = pipelined.zrem(zset(connection.topic), PresenceEntry.of(connection.id, connection.member).value)
        forget(setOf(connection.topic), now)
        removed.waited()
    }

    override fun set(topic: Topic, member: PresenceMember, value: String, now: Instant) =
        (member in live(topic, now)).also { here -> if (here) redis.hset(values(topic), member.value, value) }

    override fun present(topic: Topic, now: Instant) = asking(topic, now)()

    override fun present(topics: Set<Topic>, now: Instant): Map<Topic, Map<PresenceMember, String?>> =
        topics.associateWith { asking(it, now) }.mapValues { (_, answer) -> answer() }

    private fun asking(topic: Topic, now: Instant): () -> Map<PresenceMember, String?> {
        val carried = pipelined.hgetall(values(topic))
        val here = pipelined.zrange(zset(topic), stillLive(now))
        return {
            val values = carried.waited()
            here.waited().map { PresenceEntry.of(it).member }.toSet().associateWith { member -> values[member.value] }
        }
    }

    override fun sweep(now: Instant): Set<Topic> {
        if (redis.set(sweeping, "1", SetArgs.Builder.nx().px(sweepWindow.toMillis())) == null) return emptySet()
        val trimmed = redis.smembers(index).map(Topic::of).associateWith { topic ->
            pipelined.zremrangebyscore(zset(topic), Range.create(Double.NEGATIVE_INFINITY, now.toEpochMilli().toDouble())) to pipelined.zcard(zset(topic))
        }
        val emptied = trimmed.filterValues { (_, remaining) -> remaining.waited() == 0L }.keys
        if (emptied.isNotEmpty()) redis.srem(index, *emptied.map { it.value }.toTypedArray())
        val swept = trimmed.filterValues { (removed, _) -> removed.waited() > 0 }.keys
        forget(swept, now)
        return swept
    }

    private fun live(topic: Topic, now: Instant) = redis.zrange(zset(topic), stillLive(now)).map { PresenceEntry.of(it).member }.toSet()

    private fun stillLive(now: Instant) = ZRange.byScore(now.toEpochMilli().toDouble(), Double.POSITIVE_INFINITY)

    private fun forget(topics: Set<Topic>, now: Instant) {
        val reads = topics.associateWith { pipelined.zrange(zset(it), stillLive(now)) to pipelined.hkeys(values(it)) }
        reads.mapNotNull { (topic, read) ->
            val (entries, carried) = read
            val here = entries.waited().map { PresenceEntry.of(it).member.value }.toSet()
            val gone = carried.waited().filter { it !in here }
            if (gone.isEmpty()) null else pipelined.hdel(values(topic), *gone.toTypedArray())
        }.forEach { it.waited() }
    }

    override fun close() {
        connection.close()
        supplier.close()
    }

    private val index = "$prefix:keys"

    private val sweeping = "$prefix:sweeping"

    private fun zset(topic: Topic) = "$prefix:${topic.value}"

    private fun values(topic: Topic) = "$prefix:values:${topic.value}"
}

private class PresenceEntry private constructor(value: String) : StringValue(value) {
    val member get() = PresenceMember.of(value.substringAfter('|'))

    companion object : NonBlankStringValueFactory<PresenceEntry>(::PresenceEntry) {
        fun of(connection: ConnectionId, member: PresenceMember) = of("$connection|$member")
    }
}

private val WAIT = Duration.ofSeconds(1)

// Nodes sharing a prefix sweep once per window between them. Reads skip expired entries, so a skipped sweep only delays the redraw.
private val SWEEP_WINDOW = Duration.ofSeconds(5)

private fun <T> RedisFuture<T>.waited(): T = get(WAIT.toMillis(), MILLISECONDS)
