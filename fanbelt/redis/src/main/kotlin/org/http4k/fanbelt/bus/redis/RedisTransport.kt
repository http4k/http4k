package org.http4k.fanbelt.bus.redis

import io.lettuce.core.RedisChannelHandler
import io.lettuce.core.RedisClient
import io.lettuce.core.RedisConnectionStateListener
import io.lettuce.core.pubsub.RedisPubSubAdapter
import org.http4k.core.Uri
import org.http4k.events.Events
import org.http4k.fanbelt.bus.BackplaneDisconnected
import org.http4k.fanbelt.bus.BackplaneSubscribeDelayed
import org.http4k.fanbelt.bus.ChannelName
import org.http4k.fanbelt.bus.Interest
import org.http4k.fanbelt.bus.Topic
import org.http4k.fanbelt.bus.Transport
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.redis.RedisSupplier
import java.net.SocketAddress
import java.time.Duration
import java.util.UUID
import java.util.concurrent.TimeUnit.MILLISECONDS
import java.util.concurrent.TimeoutException

/**
 * A Transport over Redis pub/sub.
 */
class RedisTransport internal constructor(private val supplier: RedisSupplier, private val channel: ChannelName) : Transport {
    constructor(uri: Uri, channel: ChannelName = ChannelName.default) : this(RedisSupplier.Owned(uri), channel)

    constructor(client: RedisClient, channel: ChannelName = ChannelName.default) : this(RedisSupplier.Borrowed(client), channel)

    private val node = UUID.randomUUID().toString()

    @Volatile
    private var connected: Connected? = null

    private class Connected(client: RedisClient, val events: Events) {
        val publisher = client.connect()
        val subscriber = client.connectPubSub()
    }

    override fun send(topics: Set<Topic>) {
        val publisher = started().publisher.async()
        topics.forEach { publisher.publish(channelFor(Interest.of(it)), "$node ${it.value}") }
    }

    override fun interested(interest: Interest) {
        val connection = started()
        val subscribing = connection.subscriber.async().subscribe(channelFor(interest)).toCompletableFuture()
        try {
            subscribing.get(SUBSCRIBE_WAIT.toMillis(), MILLISECONDS)
        } catch (_: TimeoutException) {
            connection.events(BackplaneSubscribeDelayed(interest))
        }
    }

    override fun uninterested(interest: Interest) {
        started().subscriber.async().unsubscribe(channelFor(interest))
    }

    private fun started() = connected ?: error("RedisTransport not started")

    private fun channelFor(interest: Interest) = "${channel.value}:${interest.value}"

    override fun start(runtime: AppRuntime, received: (Topic) -> Unit, reconnected: () -> Unit) {
        supplier.start()
        val connection = Connected(supplier.client, runtime.events)
        connected = connection
        connection.subscriber.addListener(object : RedisConnectionStateListener {
            override fun onRedisDisconnected(connection: RedisChannelHandler<*, *>) {
                runtime.events(BackplaneDisconnected(IllegalStateException("redis connection lost")))
            }

            override fun onRedisConnected(connection: RedisChannelHandler<*, *>, socketAddress: SocketAddress) = reconnected()
        })
        connection.subscriber.addListener(object : RedisPubSubAdapter<String, String>() {
            override fun message(channel: String, message: String) {
                val (from, topic) = message.split(' ', limit = 2)
                if (from != node) received(Topic.of(topic))
            }
        })
    }

    override fun close() {
        val connection = connected ?: return
        connected = null
        connection.subscriber.close()
        connection.publisher.close()
        supplier.close()
    }
}

private val SUBSCRIBE_WAIT = Duration.ofSeconds(1)
