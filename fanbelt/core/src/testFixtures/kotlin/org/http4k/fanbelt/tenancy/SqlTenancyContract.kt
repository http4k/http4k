package org.http4k.fanbelt.tenancy

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import com.natpryce.hamkrest.throws
import org.http4k.fanbelt.feature.Changes
import org.http4k.fanbelt.feature.Feature
import org.http4k.fanbelt.feature.Hidden
import org.http4k.fanbelt.store.Tables
import org.http4k.fanbelt.store.sql
import org.http4k.fanbelt.store.theatres
import org.junit.jupiter.api.Test
import java.sql.SQLException

/**
 * How a tenancy reads across every tenant with SQL, on SQL storage.
 */
abstract class SqlTenancyContract : TenancyContract() {
    @Test
    fun `the app's own SQL write in a tenant that doesn't exist is hidden`() {
        assertThat(infra.scope(acme).execute(Stamps.stamp, Unit, "first"), equalTo(Hidden))

        PlainTenancy.create(infra, acme)
        assertThat(infra.scope(acme).execute(Stamps.stamp, Unit, "first"), equalTo(Changes.of(emptySet(), Unit)))
    }

    @Test
    fun `a directory's SQL reads across every tenant, and can't write`() {
        tenancy.open(infra, acme, "ann", Opening("Midnight Owls", "London"))
        tenancy.open(infra, globex, "ann", Opening("Hamlet", "Paris"))

        val counted = infra.read(theatres, Theatre::class) { directory ->
            directory.sql { connection ->
                connection.prepareStatement("SELECT COUNT(*) FROM theatres WHERE tenant IN (?, ?)").use { query ->
                    query.setString(1, acme.value)
                    query.setString(2, globex.value)
                    query.executeQuery().use { it.next(); it.getInt(1) }
                }
            }
        }
        assertThat(counted, equalTo(2))

        assertThat({
            infra.read(theatres, Theatre::class) { directory ->
                directory.sql { connection ->
                    connection.prepareStatement("DELETE FROM theatres WHERE tenant = ?").use { it.setString(1, acme.value); it.executeUpdate() }
                }
            }
        }, throws<SQLException>())
    }
}

private object Stamps : Feature<Tables, Unit>({ it }) {
    val stamp by operation { tables, _, id: String ->
        tables.sql { sql ->
            sql.connection.prepareStatement("INSERT INTO theatres (tenant, id, doc) VALUES (?, ?, CAST(? AS JSON))").use { insert ->
                insert.setString(1, sql.tenant.value)
                insert.setString(2, id)
                insert.setString(3, "{}")
                insert.executeUpdate()
            }
        }
        Changes.none()
    }
}
