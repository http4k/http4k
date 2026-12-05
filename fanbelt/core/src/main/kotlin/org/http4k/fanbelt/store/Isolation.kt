package org.http4k.fanbelt.store

import java.sql.Connection

/**
 * How much a SQL transaction sees of others running beside it. [jdbc] is the level as `java.sql.Connection` names it.
 */
enum class Isolation(val jdbc: Int) {
    ReadCommitted(Connection.TRANSACTION_READ_COMMITTED),
    RepeatableRead(Connection.TRANSACTION_REPEATABLE_READ),
    Serializable(Connection.TRANSACTION_SERIALIZABLE),
}
