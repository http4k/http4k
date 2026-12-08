package org.http4k.fanbelt.store.jooq

import org.http4k.fanbelt.store.LocksContract
import org.http4k.format.Moshi

class PostgresJooqLocksTest : LocksContract() {
    override val locks = postgres().storage(Moshi).locks
    override val elsewhere = postgres().storage(Moshi).locks
}
