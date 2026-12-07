package org.http4k.fanbelt.tenancy

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import com.natpryce.hamkrest.throws
import org.http4k.fanbelt.store.theatres
import org.junit.jupiter.api.Test
import java.sql.SQLException

/**
 * How a tenancy reads across every tenant with SQL, on SQL storage.
 */
abstract class SqlTenancyContract : TenancyContract() {
    @Test
    fun `a directory's SQL reads across every tenant, and can't write`() {
        val tenancy = Tenancy(infra, create = BoxOffice.open)
        tenancy.create(acme, "ann", Opening("Midnight Owls", "London"))
        tenancy.create(globex, "ann", Opening("Hamlet", "Paris"))

        val counted = tenancy.read(theatres, Theatre::class) { directory ->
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
            tenancy.read(theatres, Theatre::class) { directory ->
                directory.sql { connection ->
                    connection.prepareStatement("DELETE FROM theatres WHERE tenant = ?").use { it.setString(1, acme.value); it.executeUpdate() }
                }
            }
        }, throws<SQLException>())
    }
}
