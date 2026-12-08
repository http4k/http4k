package org.http4k.fanbelt.store.jooq

import org.http4k.fanbelt.store.LocksContract
import org.http4k.format.Moshi

class MySqlJooqLocksTest : LocksContract() {
    override val locks = mysql().storage(Moshi).locks
    override val elsewhere = mysql().storage(Moshi).locks
}
