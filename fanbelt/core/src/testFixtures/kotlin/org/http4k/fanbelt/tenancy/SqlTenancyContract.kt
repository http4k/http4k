package org.http4k.fanbelt.tenancy

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import com.natpryce.hamkrest.throws
import org.http4k.fanbelt.feature.Changes
import org.http4k.fanbelt.feature.Feature
import org.http4k.fanbelt.feature.Hidden
import org.http4k.fanbelt.feature.Rejected
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.input.FieldName
import org.http4k.fanbelt.store.Note
import org.http4k.fanbelt.store.RowId
import org.http4k.fanbelt.store.Tables
import org.http4k.fanbelt.store.invoke
import org.http4k.fanbelt.store.notes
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
        assertThat(infra.scope(acme).execute(Ledger.enter, Unit, "first"), equalTo(Hidden))

        PlainTenancy.create(infra, acme)
        assertThat(infra.scope(acme).execute(Ledger.enter, Unit, "first"), equalTo(Changes.of(emptySet(), Unit)))
        assertThat(infra.entries(acme), equalTo(listOf("first")))
    }

    @Test
    fun `the app's own SQL is undone with the operation that refuses or fails, along with its documents`() {
        PlainTenancy.create(infra, acme)

        assertThat(infra.scope(acme).execute(Ledger.refused, Unit, "refused"), equalTo(Rejected(FieldName.of("entry"), "Not today")))
        assertThat({ infra.scope(acme).execute(Ledger.failing, Unit, "failed") }, throws<IllegalStateException>())

        assertThat(infra.entries(acme), equalTo(emptyList()))
        assertThat(infra.scope(acme).read(boxOffice.shows), equalTo(emptyList()))
    }

    @Test
    fun `deleting a tenant deletes its rows in the app's own tables that refer to it`() {
        listOf(acme, globex).forEach { PlainTenancy.create(infra, it) }
        listOf(acme, globex).forEach { infra.scope(it).execute(Ledger.enter, Unit, "kept") }

        PlainTenancy.delete(infra, acme)

        assertThat(infra.entries(acme), equalTo(emptyList()))
        assertThat(infra.entries(globex), equalTo(listOf("kept")))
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

private object Ledger : Feature<Tables, Unit>({ it }) {
    val enter by operation { tables, _, entry: String ->
        tables.write(entry)
        Changes.none()
    }

    val refused by operation { tables, _, entry: String ->
        tables.writeWithNote(entry)
        Rejected(FieldName.of("entry"), "Not today")
    }

    val failing by operation<String, Unit> { tables, _, entry ->
        tables.writeWithNote(entry)
        error("The operation failed after writing")
    }

    private fun Tables.writeWithNote(entry: String) {
        write(entry)
        this<RowId, Note>(notes).insert(Note(RowId.of(entry), entry, null, 1))
    }

    private fun Tables.write(entry: String) = sql { sql ->
        sql.connection.prepareStatement("INSERT INTO ledger (tenant, entry) VALUES (?, ?)").use { insert ->
            insert.setString(1, sql.tenant.value)
            insert.setString(2, entry)
            insert.executeUpdate()
        }
    }
}

private fun AppInfra.entries(tenant: TenantId) = read { directory ->
    directory.sql { connection ->
        connection.prepareStatement("SELECT entry FROM ledger WHERE tenant = ?").use { query ->
            query.setString(1, tenant.value)
            query.executeQuery().use { rows -> generateSequence { rows.takeIf { it.next() }?.getString(1) }.toList() }
        }
    }
}
