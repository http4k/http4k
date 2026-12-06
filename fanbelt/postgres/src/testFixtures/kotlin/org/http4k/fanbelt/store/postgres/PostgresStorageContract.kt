package org.http4k.fanbelt.store.postgres

import com.natpryce.hamkrest.assertion.assertThat
import com.natpryce.hamkrest.equalTo
import org.http4k.fanbelt.eventually
import org.http4k.fanbelt.store.DocumentStorage
import org.http4k.fanbelt.store.LockKey
import org.http4k.fanbelt.store.Note
import org.http4k.fanbelt.store.RowId
import org.http4k.fanbelt.store.SqlDatabase
import org.http4k.fanbelt.store.eq
import org.http4k.fanbelt.store.invoke
import org.http4k.fanbelt.store.notes
import org.http4k.fanbelt.store.sql
import org.http4k.fanbelt.tenancy.TenantId
import org.junit.jupiter.api.Test
import org.postgresql.ds.PGSimpleDataSource
import java.sql.Connection
import java.sql.DriverManager
import java.util.concurrent.CountDownLatch
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit.SECONDS
import java.util.concurrent.atomic.AtomicInteger
import javax.sql.DataSource

/**
 * What a storage promises on Postgres: how its writes lock and retry with each `WriteLocking`, and that it names the tenant for row-level security.
 */
abstract class PostgresStorageContract {
    abstract fun storage(dataSource: DataSource, database: SqlDatabase): DocumentStorage

    private val app = "writes-${System.nanoTime()}"
    private val dataSource = PGSimpleDataSource().apply { setURL("$postgresUrl&ApplicationName=$app") }
    private val storage by lazy { storage(dataSource, PostgresDatabase()) }
    private val keyed by lazy { storage(dataSource, PostgresDatabase(KeyLocking)) }
    private val random = LockKey.of("random")
    private val eng = LockKey.of("eng")
    private val acme = TenantId.of("acme-${System.nanoTime()}")
    private val globex = TenantId.of("globex-${System.nanoTime()}")

    @Test
    fun `concurrent writes to one tenant queue rather than retry, and none is lost`() {
        storage.write { it.tables(acme)<RowId, Note>(notes).insert(Note(RowId.of("counter"), "count", null, 0)) }
        val writers = Executors.newFixedThreadPool(16)

        val attempts = AtomicInteger()

        val outcomes = (1..50).map {
            writers.submit<Result<Unit>> {
                runCatching {
                    storage.write {
                        attempts.incrementAndGet()
                        it.tables(acme)<RowId, Note>(notes).update(RowId.of("counter")) { note -> note.copy(size = note.size + 1) }
                    }
                }
            }
        }.map { it.get(60, SECONDS) }
        writers.shutdown()

        assertThat(outcomes.count { it.isFailure }, equalTo(0))
        assertThat(attempts.get(), equalTo(50))
        assertThat(storage.read { it.tables(acme)<RowId, Note>(notes).get(RowId.of("counter")) }?.size, equalTo(50))
    }

    @Test
    fun `with key locks, concurrent writes to one key wait and retry, and none is lost or fails`() {
        keyed.write { it.tables(acme)<RowId, Note>(notes).insert(Note(RowId.of("counter"), "count", null, 0)) }
        val writers = Executors.newFixedThreadPool(16)

        val outcomes = (1..50).map {
            writers.submit<Result<Unit>> {
                runCatching {
                    keyed.write { it.tables(acme, random)<RowId, Note>(notes).update(RowId.of("counter")) { note -> note.copy(size = note.size + 1) } }
                }
            }
        }.map { it.get(60, SECONDS) }
        writers.shutdown()

        assertThat(outcomes.count { it.isFailure }, equalTo(0))
        assertThat(keyed.read { it.tables(acme)<RowId, Note>(notes).get(RowId.of("counter")) }?.size, equalTo(50))
    }

    @Test
    fun `writes in different tenants never make each other retry`() {
        val bothRead = CyclicBarrier(2)
        val writers = Executors.newFixedThreadPool(2)

        val attempts = listOf(acme, globex).map { tenant ->
            writers.submit<Int> {
                var attempt = 0
                storage.write { tenants ->
                    val table = tenants.tables(tenant)<RowId, Note>(notes)
                    table.page(where = Note::topic eq "scan")
                    if (attempt++ == 0) bothRead.await(10, SECONDS)
                    table.insert(Note(RowId.of("n"), "scan", null, 1))
                }
                attempt
            }
        }.map { it.get(60, SECONDS) }
        writers.shutdown()

        assertThat(attempts, equalTo(listOf(1, 1)))
        assertThat(listOf(acme, globex).map { tenant -> storage.read { it.tables(tenant)<RowId, Note>(notes).page().items.size } }, equalTo(listOf(1, 1)))
    }

    @Test
    fun `the tenant lock ignores keys`() {
        assertThat(storage.waits(holding = random, wanting = eng), equalTo(true))
    }

    @Test
    fun `with key locks, writes to different keys of one tenant don't wait for each other, but writes to one key or the whole tenant do`() {
        assertThat(keyed.waits(holding = random, wanting = eng), equalTo(false))
        assertThat(keyed.waits(holding = random, wanting = random), equalTo(true))
        assertThat(keyed.waits(holding = random, wanting = null), equalTo(true))
        assertThat(keyed.waits(holding = null, wanting = random), equalTo(true))
    }

    @Test
    fun `with key locks, writes with different keys that change the same row retry rather than lose an update`() {
        keyed.write { it.tables(acme)<RowId, Note>(notes).insert(Note(RowId.of("counter"), "count", null, 0)) }
        val bothRead = CyclicBarrier(2)
        val writers = Executors.newFixedThreadPool(2)

        val attempts = listOf(random, eng).map { key ->
            writers.submit<Int> {
                var attempt = 0
                keyed.write { tenants ->
                    val table = tenants.tables(acme, key)<RowId, Note>(notes)
                    table.get(RowId.of("counter"))
                    if (attempt++ == 0) bothRead.await(10, SECONDS)
                    table.update(RowId.of("counter")) { note -> note.copy(size = note.size + 1) }
                }
                attempt
            }
        }.map { it.get(60, SECONDS) }
        writers.shutdown()

        assertThat(attempts.sum(), equalTo(3))
        assertThat(keyed.read { it.tables(acme)<RowId, Note>(notes).get(RowId.of("counter")) }?.size, equalTo(2))
    }

    @Test
    fun `a raw query that forgets the tenant still sees only the tenant's rows`() {
        val mine = TenantId.of("rls-mine-${System.nanoTime()}")
        provisionRowLevelSecurity(mine, TenantId.of("rls-theirs-${System.nanoTime()}"))
        val asApp = storage(PGSimpleDataSource().apply { setURL(postgresUrl.substringBefore('?')); user = APP_USER }, PostgresDatabase())

        val seen = asApp.write { tenants -> tenants.tables(mine).sql { ids(it.connection) } }

        assertThat(seen, equalTo(setOf("$mine-1")))
    }

    @Test
    fun `a connection that never set the tenant sees nothing`() {
        provisionRowLevelSecurity(TenantId.of("rls-mine-${System.nanoTime()}"), TenantId.of("rls-theirs-${System.nanoTime()}"))

        val seen = DriverManager.getConnection(postgresUrl.substringBefore('?'), APP_USER, "").use(::ids)

        assertThat(seen, equalTo(emptySet<String>()))
    }

    private fun provisionRowLevelSecurity(mine: TenantId, theirs: TenantId) = DriverManager.getConnection(postgresUrl).use { admin ->
        admin.createStatement().use {
            it.execute("create table if not exists rls_notes (tenant varchar(100) not null, id varchar(100) not null, primary key (tenant, id))")
            it.execute("alter table rls_notes enable row level security")
            it.execute("drop policy if exists tenant_rows on rls_notes")
            it.execute("create policy tenant_rows on rls_notes using (tenant = current_setting('fanbelt.tenant', true))")
            it.execute("do $$ begin if not exists (select from pg_roles where rolname = '$APP_USER') then create role $APP_USER login; end if; end $$")
            it.execute("grant select on rls_notes to $APP_USER")
            it.execute("insert into rls_notes values ('$mine', '$mine-1'), ('$theirs', '$theirs-1')")
        }
    }

    private fun ids(connection: Connection) = connection.createStatement().use { statement ->
        statement.executeQuery("select id from rls_notes").use { rows -> generateSequence { if (rows.next()) rows.getString(1) else null }.toSet() }
    }

    private fun DocumentStorage.waits(holding: LockKey?, wanting: LockKey?): Boolean {
        val held = CountDownLatch(1)
        val release = CountDownLatch(1)
        val got = CountDownLatch(1)
        val writers = Executors.newFixedThreadPool(2)

        val first = writers.submit {
            write {
                it.tables(acme, holding)
                held.countDown()
                release.await(10, SECONDS)
            }
        }
        held.await(10, SECONDS)
        val second = writers.submit { write { it.tables(acme, wanting); got.countDown() } }
        eventually { got.count == 0L || blocked() }
        val waited = got.count != 0L
        release.countDown()
        first.get(10, SECONDS)
        second.get(10, SECONDS)
        writers.shutdown()
        return waited
    }

    private fun blocked() = DriverManager.getConnection(postgresUrl).use { connection ->
        connection.createStatement().use {
            it.executeQuery("select count(*) from pg_stat_activity where application_name = '$app' and cardinality(pg_blocking_pids(pid)) > 0")
                .run { next(); getInt(1) > 0 }
        }
    }
}

private const val APP_USER = "fanbelt_rls_app"
