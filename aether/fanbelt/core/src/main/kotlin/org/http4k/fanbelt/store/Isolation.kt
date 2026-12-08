package org.http4k.fanbelt.store

import java.sql.Connection

/**
 * How much a SQL transaction sees of others running beside it. [jdbc] is the level as `java.sql.Connection` names it.
 */
enum class Isolation(val jdbc: Int, val sql: String) {
    ReadCommitted(Connection.TRANSACTION_READ_COMMITTED, "READ COMMITTED"),
    RepeatableRead(Connection.TRANSACTION_REPEATABLE_READ, "REPEATABLE READ"),
    Serializable(Connection.TRANSACTION_SERIALIZABLE, "SERIALIZABLE"),
}
