package org.http4k.fanbelt.store.jooq

import org.http4k.format.Moshi

class MySqlJooqTenantSqlTest : JooqTenantSqlContract() {
    override val storage by lazy { mysql().storage(Moshi) }
}
