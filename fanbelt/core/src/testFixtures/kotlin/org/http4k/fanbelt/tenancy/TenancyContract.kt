package org.http4k.fanbelt.tenancy

import com.natpryce.hamkrest.absent
import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import com.natpryce.hamkrest.throws
import org.http4k.fanbelt.bus.Topic
import org.http4k.fanbelt.feature.Changes
import org.http4k.fanbelt.feature.Feature
import org.http4k.fanbelt.feature.Rejected
import org.http4k.fanbelt.infrastructure.AppInfra
import org.http4k.fanbelt.infrastructure.AppRuntime
import org.http4k.fanbelt.input.FieldName
import org.http4k.fanbelt.job.JobRow
import org.http4k.fanbelt.store.DocumentStorage
import org.http4k.fanbelt.store.Identified
import org.http4k.fanbelt.store.Note
import org.http4k.fanbelt.store.PagingJson
import org.http4k.fanbelt.store.RowId
import org.http4k.fanbelt.store.Rows
import org.http4k.fanbelt.store.Tables
import org.http4k.fanbelt.store.eq
import org.http4k.fanbelt.store.invoke
import org.http4k.fanbelt.store.notes
import org.http4k.fanbelt.store.oneOf
import org.http4k.fanbelt.store.record
import org.http4k.format.AutoMarshallingJson
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test

/**
 * How a tenancy creates, reads and deletes tenants, over any document storage.
 */
abstract class TenancyContract {
    abstract fun storage(runtime: AppRuntime, json: AutoMarshallingJson<*>): DocumentStorage

    data class Theatre(override val id: TenantId, val name: String) : Identified<TenantId>

    data class Opening(val theatre: TenantId, val name: String, val show: String)

    private object BoxOffice : Feature<Tables, String>({ it }) {
        val open by operation { tables, _, opening: Opening ->
            if (opening.show.isBlank()) return@operation Rejected(FieldName.of("show"), "A theatre opens with a show")
            val theatre = Theatre(opening.theatre, opening.name).also(tables.record(Theatre::class)::insert)
            tables<RowId, Note>(notes).insert(Note(RowId.of("first"), opening.show, null, 1))
            Changes.of(emptySet(), theatre)
        }

        val forgetful by operation { _, _, opening: Opening -> Changes.of(emptySet(), Theatre(opening.theatre, opening.name)) }

        val close by operation { _, actor, _: Unit ->
            if (actor != "owner") return@operation Rejected(FieldName.of("theatre"), "Only its owner closes a theatre")
            Changes.of(emptySet(), Unit)
        }

        val shows by state { tables -> tables<RowId, Note>(notes).page().map { it.topic } }
    }

    private val infra = AppInfra(AppRuntime(events = {})) { storage(it, PagingJson) }.apply { start() }
    private val run = System.nanoTime()
    private val acme = TenantId.of("acme-$run")
    private val globex = TenantId.of("globex-$run")

    @AfterEach
    fun stop() {
        infra.close()
        infra.runtime.close()
    }

    @Test
    fun `a tenant exists once its record is created, and the record is a state in it`() {
        val tenancy = Tenancy<Theatre>(infra)

        assertThat(tenancy.create(Theatre(acme, "Lyric")), equalTo(Changes.of(emptySet(), Theatre(acme, "Lyric"))))

        assertThat(tenancy.read { it.get(acme) }, equalTo(Theatre(acme, "Lyric")))
        assertThat(tenancy.read { it.get(globex) }, absent())
        assertThat(infra.scope(acme).read(tenancy.record), equalTo(Theatre(acme, "Lyric")))
    }

    @Test
    fun `creating a tenant that exists is rejected`() {
        val tenancy = Tenancy<Theatre>(infra)
        tenancy.create(Theatre(acme, "Lyric"))

        assertThat(tenancy.create(Theatre(acme, "Globe")), equalTo(Rejected(FieldName.of("tenant"), "$acme already exists")))
        assertThat(infra.scope(acme).read(tenancy.record), equalTo(Theatre(acme, "Lyric")))
    }

    @Test
    fun `the app's operation writes a new tenant's first facts and its record, and a tenant it rejects is not created`() {
        val tenancy = Tenancy(infra, create = BoxOffice.open)

        assertThat(tenancy.create(acme, "ann", Opening(acme, "Lyric", "Midnight Owls")), equalTo(Changes.of(emptySet(), Theatre(acme, "Lyric"))))
        assertThat(infra.scope(acme).read(BoxOffice.shows), equalTo(listOf("Midnight Owls")))

        assertThat(tenancy.create(globex, "ann", Opening(globex, "Globe", "")), equalTo(Rejected(FieldName.of("show"), "A theatre opens with a show")))
        assertThat(tenancy.read { it.get(globex) }, absent())
    }

    @Test
    fun `a record for another tenant is a mistake in the app, and creates nothing`() {
        val tenancy = Tenancy(infra, create = BoxOffice.open)

        assertThat({ tenancy.create(globex, "ann", Opening(acme, "Lyric", "Midnight Owls")) }, throws<IllegalArgumentException>())
        assertThat(tenancy.read { it.get(globex) }, absent())
        assertThat(tenancy.read { it.get(acme) }, absent())
    }

    @Test
    fun `a create operation that doesn't keep the tenant's record is a mistake in the app, and creates nothing`() {
        val tenancy = Tenancy(infra, create = BoxOffice.forgetful)

        assertThat({ tenancy.create(acme, "ann", Opening(acme, "Lyric", "Midnight Owls")) }, throws<IllegalArgumentException>())
        assertThat(tenancy.read { it.get(acme) }, absent())
    }

    @Test
    fun `tenants are read as a table across every tenant, a page at a time`() {
        val tenancy = Tenancy<Theatre>(infra)
        val initech = TenantId.of("initech-$run")
        listOf(acme, globex, initech).forEach { tenancy.create(Theatre(it, it.value)) }
        val these = Theatre::id oneOf setOf(acme, globex, initech)

        val first = tenancy.read { it.page(these, limit = 2) }
        assertThat(first.items, equalTo(listOf(Theatre(acme, acme.value), Theatre(globex, globex.value))))
        assertThat(tenancy.read { it.page(these, after = first.next, limit = 2) }, equalTo(Rows(listOf(Theatre(initech, initech.value)), null)))
    }

    @Test
    fun `deleting a tenant runs the app's operation, then removes its record, and with it every row and recorded job it has`() {
        val tenancy = Tenancy(infra, create = BoxOffice.open, delete = BoxOffice.close)
        tenancy.create(acme, "ann", Opening(acme, "Lyric", "Midnight Owls"))
        tenancy.create(globex, "ann", Opening(globex, "Globe", "Hamlet"))
        val job = Topic.of("@charge/$acme/42")
        infra.storage.write { it.globalTables().jobs().insert(JobRow(job)) }

        assertThat(tenancy.delete(acme, "owner"), equalTo(Changes.of(emptySet(), Unit)))

        assertThat(tenancy.read { it.get(acme) }, absent())
        assertThat(infra.storage.read { it.globalTables().jobs().page(JobRow::id eq job).items }, equalTo(emptyList()))
        assertThat(infra.scope(globex).read(BoxOffice.shows), equalTo(listOf("Hamlet")))

        tenancy.create(acme, "ann", Opening(acme, "Rose", "Swan Lake"))
        assertThat(infra.scope(acme).read(BoxOffice.shows), equalTo(listOf("Swan Lake")))
    }

    @Test
    fun `a delete the app's operation rejects deletes nothing`() {
        val tenancy = Tenancy(infra, create = BoxOffice.open, delete = BoxOffice.close)
        tenancy.create(acme, "ann", Opening(acme, "Lyric", "Midnight Owls"))

        assertThat(tenancy.delete(acme, "ann"), equalTo(Rejected(FieldName.of("theatre"), "Only its owner closes a theatre")))

        assertThat(tenancy.read { it.get(acme) }, equalTo(Theatre(acme, "Lyric")))
        assertThat(infra.scope(acme).read(BoxOffice.shows), equalTo(listOf("Midnight Owls")))
    }

    @Test
    fun `deleting a tenant that doesn't exist is rejected`() {
        val tenancy = Tenancy<Theatre>(infra)

        assertThat(tenancy.delete(acme), equalTo(Rejected(FieldName.of("tenant"), "$acme doesn't exist")))
    }

    @Test
    fun `a tenancy with no delete operation always deletes`() {
        val tenancy = Tenancy<Theatre>(infra)
        tenancy.create(Theatre(acme, "Lyric"))

        assertThat(tenancy.delete(acme), equalTo(Changes.of(emptySet(), Unit)))
        assertThat(tenancy.read { it.get(acme) }, absent())
    }
}
