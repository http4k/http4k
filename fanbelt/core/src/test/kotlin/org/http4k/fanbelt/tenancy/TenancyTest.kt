package org.http4k.fanbelt.tenancy

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import com.natpryce.hamkrest.throws
import org.http4k.fanbelt.feature.Changes
import org.http4k.fanbelt.feature.Feature
import org.http4k.fanbelt.feature.Rejected
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.input.FieldName
import org.http4k.fanbelt.store.Identified
import org.http4k.fanbelt.store.RowId
import org.http4k.fanbelt.store.Rows
import org.http4k.fanbelt.store.Table
import org.http4k.fanbelt.store.TableName
import org.http4k.fanbelt.store.invoke
import org.http4k.fanbelt.testing.infrastructure.TestScheduler
import org.junit.jupiter.api.Test

class TenancyTest {
    private data class Theatre(override val id: TenantId, val name: String) : Identified<TenantId>

    private data class Opening(val theatre: TenantId, val name: String, val show: String)

    private data class Show(override val id: RowId, val title: String) : Identified<RowId>

    private object BoxOffice : Feature<Table<RowId, Show>, String>({ tables -> tables(SHOWS) }) {
        val open by operation { shows, _, opening: Opening ->
            if (opening.show.isBlank()) return@operation Rejected(FieldName.of("show"), "A theatre opens with a show")
            shows.insert(Show(RowId.of("first"), opening.show))
            Changes.of(emptySet(), Theatre(opening.theatre, opening.name))
        }

        val shows by state { shows -> shows.page().map { it.title } }
    }

    private val infra = AppInfra(AppRuntime(scheduler = TestScheduler())).apply { start() }
    private val acme = TenantId.of("acme")
    private val globex = TenantId.of("globex")

    @Test
    fun `a tenant exists once its record is created, and the record is a state in it`() {
        val tenancy = Tenancy<Theatre>(infra)

        assertThat(tenancy.create(Theatre(acme, "Lyric")), equalTo(Changes.of(emptySet(), Theatre(acme, "Lyric"))))

        assertThat(tenancy.exists(acme), equalTo(true))
        assertThat(tenancy.exists(globex), equalTo(false))
        assertThat(infra.scope(acme).read(tenancy.record), equalTo(Theatre(acme, "Lyric")))
    }

    @Test
    fun `creating a tenant that exists is rejected`() {
        val tenancy = Tenancy<Theatre>(infra)
        tenancy.create(Theatre(acme, "Lyric"))

        assertThat(tenancy.create(Theatre(acme, "Globe")), equalTo(Rejected(FieldName.of("tenant"), "acme already exists")))
        assertThat(infra.scope(acme).read(tenancy.record), equalTo(Theatre(acme, "Lyric")))
    }

    @Test
    fun `the app's operation writes a new tenant's first facts and its record, and a tenant it rejects is not created`() {
        val tenancy = Tenancy(infra, create = BoxOffice.open)

        assertThat(tenancy.create(acme, "ann", Opening(acme, "Lyric", "Midnight Owls")), equalTo(Changes.of(emptySet(), Theatre(acme, "Lyric"))))
        assertThat(infra.scope(acme).read(BoxOffice.shows), equalTo(listOf("Midnight Owls")))

        assertThat(tenancy.create(globex, "ann", Opening(globex, "Globe", "")), equalTo(Rejected(FieldName.of("show"), "A theatre opens with a show")))
        assertThat(tenancy.exists(globex), equalTo(false))
    }

    @Test
    fun `a record for another tenant is a mistake in the app, and creates nothing`() {
        val tenancy = Tenancy(infra, create = BoxOffice.open)

        assertThat({ tenancy.create(globex, "ann", Opening(acme, "Lyric", "Midnight Owls")) }, throws<IllegalArgumentException>())
        assertThat(tenancy.exists(globex), equalTo(false))
        assertThat(tenancy.exists(acme), equalTo(false))
    }

    @Test
    fun `tenants are listed a page at a time, oldest first`() {
        val tenancy = Tenancy<Theatre>(infra)
        val initech = TenantId.of("initech")
        listOf(acme, globex, initech).forEach { tenancy.create(Theatre(it, it.value)) }

        val first = tenancy.page(limit = 2)
        assertThat(first.items, equalTo(listOf(Theatre(acme, "acme"), Theatre(globex, "globex"))))
        assertThat(tenancy.page(after = first.next, limit = 2), equalTo(Rows(listOf(Theatre(initech, "initech")), null)))
    }
}

private val SHOWS = TableName.of("shows")
