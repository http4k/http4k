package org.http4k.fanbelt.feature

data class ActorKey<Actor : Any, Key : Any>(val actor: Actor, val key: Key)
