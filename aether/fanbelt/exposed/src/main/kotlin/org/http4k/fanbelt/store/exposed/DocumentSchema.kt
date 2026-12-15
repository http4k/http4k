package org.http4k.fanbelt.store.exposed

import org.http4k.fanbelt.store.TableName
import org.http4k.fanbelt.store.Tenants
import org.jetbrains.exposed.v1.core.Table

/**
 * The columns of a document table.
 */
internal class DocumentSchema(name: TableName) : Table(name.value) {
    val tenant = varchar("tenant", 100)
    val id = text("id")
    val seq = long("seq").autoIncrement()
    val doc = text("doc")

    override val primaryKey = PrimaryKey(tenant, id)

    init {
        index(false, tenant, seq)
        if (name == Tenants.TABLE) uniqueIndex(tenant)
    }
}
