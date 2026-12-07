package org.http4k.fanbelt.store

import dev.forkhandles.values.AbstractComparableValue
import dev.forkhandles.values.AbstractValue
import dev.forkhandles.values.InstantValueFactory
import dev.forkhandles.values.Maskers.hidden
import dev.forkhandles.values.NonBlankStringValueFactory
import dev.forkhandles.values.StringValue
import dev.forkhandles.values.StringValueFactory
import org.http4k.fanbelt.bus.Topic
import org.http4k.fanbelt.tenancy.TenantId
import org.http4k.format.ConfigurableMoshi
import org.http4k.format.standardConfig
import org.http4k.format.value
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime

class RowId private constructor(value: String) : StringValue(value) {
    companion object : NonBlankStringValueFactory<RowId>(::RowId)
}

fun ids(vararg values: String) = values.map(RowId::of)

data class Note(override val id: RowId, val topic: String, val author: String?, val size: Int, val pinned: Boolean = false, val at: Instant? = null, val day: LocalDate? = null, val local: LocalDateTime? = null) : Identified<RowId>

val notes = TableName.of("notes")

/** Notes read across every tenant, so no other row type may share it. */
val listed = TableName.of("listed")

data class Tag(val topic: String, val n: Int) {
    override fun toString() = "$topic-$n"
}

data class Tagged(override val id: RowId, val tag: Tag, val size: Int) : Identified<RowId>

val tagged = TableName.of("tagged")

data class Named(override val id: RowId, val größe: String, val 名前: Tag) : Identified<RowId>

class Stamp private constructor(value: Instant) : AbstractValue<Instant>(value) {
    companion object : InstantValueFactory<Stamp>(::Stamp)
}

class Moment private constructor(value: Instant) : AbstractComparableValue<Moment, Instant>(value) {
    companion object : InstantValueFactory<Moment>(::Moment)
}

data class Stamped(override val id: RowId, val stamp: Stamp?, val moment: Moment? = null) : Identified<RowId>

val stamped = TableName.of("stamped")

class Hushed private constructor(value: String) : StringValue(value, hidden()) {
    companion object : StringValueFactory<Hushed>(::Hushed)
}

data class Whisper(override val id: Hushed, val text: String) : Identified<Hushed>

val whispers = TableName.of("whispers")

data class Opened(override val id: TenantId, val name: String) : Identified<TenantId>

/**
 * Keeps a record for [tenant], so that it exists and its rows can be written.
 */
fun DocumentStorage.recordTenant(tenant: TenantId) = write { it.globalTables().tenants(Opened::class).insert(Opened(tenant, tenant.value)) }

/**
 * A new tenant that exists.
 */
fun DocumentStorage.newTenant(name: String = "t") = TenantId.of("$name-${System.nanoTime()}").also(::recordTenant)

object PagingJson : ConfigurableMoshi(standardConfig().value(Stamp).value(Moment).value(Hushed).value(RowId).value(TenantId).value(Topic).done())
