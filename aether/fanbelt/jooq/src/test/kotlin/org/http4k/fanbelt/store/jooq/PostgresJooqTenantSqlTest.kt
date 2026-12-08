package org.http4k.fanbelt.store.jooq

import org.http4k.format.Moshi

class PostgresJooqTenantSqlTest : JooqTenantSqlContract() {
    override val storage by lazy { postgres().storage(Moshi) }
}
