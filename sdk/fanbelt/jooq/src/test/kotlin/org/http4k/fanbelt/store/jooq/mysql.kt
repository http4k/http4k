package org.http4k.fanbelt.store.jooq

import org.http4k.fanbelt.store.mysql.MySqlTestDatabase

fun mysql() = JooqBackend(MySqlTestDatabase.dataSource(), MySqlTestDatabase.database) {}
