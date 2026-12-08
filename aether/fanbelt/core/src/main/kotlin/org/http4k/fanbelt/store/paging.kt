package org.http4k.fanbelt.store

import dev.forkhandles.values.LongValue
import dev.forkhandles.values.LongValueFactory
import dev.forkhandles.values.Value
import kotlin.reflect.KProperty1

/**
 * Where the next page of rows starts.
 */
class Cursor private constructor(value: Long) : LongValue(value) {
    companion object : LongValueFactory<Cursor>(::Cursor)
}

data class Rows<T>(val items: List<T>, val next: Cursor?) : Iterable<T> by items

/**
 * For a Table's page: refuses a limit below 1, and a cursor on a page ordered by a field.
 */
fun Order<*>.checkPage(after: Cursor?, limit: Int?) {
    require(limit == null || limit > 0) { "a page needs a limit of at least 1: $limit" }
    require(this !is Order.By<*> || after == null) { "Pages ordered by a field have no cursor" }
}

/**
 * For a Table's page in sequence order: takes up to the limit, and a row past it means there's a next page.
 */
fun <S, T> pageOf(fetched: List<S>, limit: Int?, seq: (S) -> Long, row: (S) -> T): Rows<T> {
    val taken = if (limit == null) fetched else fetched.take(limit)
    val next = if (limit != null && fetched.size > limit) Cursor.of(seq(taken.last())) else null
    return Rows(taken.map(row), next)
}

/**
 * How a page of rows is ordered.
 */
sealed interface Order<in T> {
    data object Oldest : Order<Any?>
    data object Newest : Order<Any?>
    class By<T> @PublishedApi internal constructor(val field: KProperty1<T, *>, val descending: Boolean, val type: Class<*>, val key: (T) -> Comparable<*>?) : Order<T> {
        init {
            requireNameable(field.name)
        }
    }
}

inline fun <T, reified V : Comparable<*>> ascending(field: KProperty1<T, V?>): Order<T> = Order.By(field, false, V::class.java, field::get)

inline fun <T, reified V : Comparable<*>> descending(field: KProperty1<T, V?>): Order<T> = Order.By(field, true, V::class.java, field::get)

@JvmName("ascendingValue")
inline fun <T, reified P : Comparable<*>, V : Value<P>> ascending(field: KProperty1<T, V?>): Order<T> = Order.By(field, false, P::class.java) { field.get(it)?.value }

@JvmName("descendingValue")
inline fun <T, reified P : Comparable<*>, V : Value<P>> descending(field: KProperty1<T, V?>): Order<T> = Order.By(field, true, P::class.java) { field.get(it)?.value }

@JvmName("ascendingComparableValue")
inline fun <T, reified P : Comparable<*>, V> ascending(field: KProperty1<T, V?>): Order<T> where V : Value<P>, V : Comparable<V> =
    Order.By(field, false, P::class.java) { field.get(it)?.value }

@JvmName("descendingComparableValue")
inline fun <T, reified P : Comparable<*>, V> descending(field: KProperty1<T, V?>): Order<T> where V : Value<P>, V : Comparable<V> =
    Order.By(field, true, P::class.java) { field.get(it)?.value }

/**
 * A path to a field of a stored document.
 */
class Field<T, V> internal constructor(val path: List<String>, val get: (T) -> V) {
    init {
        path.forEach(::requireNameable)
    }
}

operator fun <T, V : Any, W> KProperty1<T, V>.div(next: KProperty1<V, W>): Field<T, W> = Field(listOf(name, next.name)) { next.get(get(it)) }

private fun <T, V> KProperty1<T, V>.asField() = Field(listOf(name), ::get)

/**
 * One condition of a Where.
 */
sealed interface Clause<T> {
    fun matches(row: T): Boolean
}

/**
 * A field equal to one of some values.
 */
class Among<T>(val field: Field<T, *>, val values: List<Any?>, val negated: Boolean) : Clause<T> {
    override fun matches(row: T) = (field.get(row) in values) != negated
}

/**
 * A string field containing some text.
 */
class Containing<T>(val field: Field<T, out String?>, val text: String) : Clause<T> {
    override fun matches(row: T) = field.get(row)?.contains(text, ignoreCase = true) == true
}

/**
 * A field above or below a bound.
 */
class Range<T> @PublishedApi internal constructor(
    val path: List<String>,
    val bound: Comparable<*>,
    val above: Boolean,
    val inclusive: Boolean,
    val type: Class<*>,
    private val key: (T) -> Comparable<*>?,
) : Clause<T> {
    init {
        path.forEach(::requireNameable)
    }

    @Suppress("UNCHECKED_CAST")
    override fun matches(row: T): Boolean {
        val compared = (key(row) as Comparable<Any>? ?: return false).compareTo(bound)
        return compared == 0 && inclusive || if (above) compared > 0 else compared < 0
    }
}

/**
 * Any one of several filters.
 */
class AnyOf<T>(val options: List<Where<T>>) : Clause<T> {
    override fun matches(row: T) = options.any { it.matches(row) }
}

/**
 * A filter on stored documents.
 */
class Where<T> @PublishedApi internal constructor(val clauses: List<Clause<T>>) {
    infix fun and(other: Where<T>) = Where(clauses + other.clauses)

    infix fun or(other: Where<T>) = Where(listOf(AnyOf(listOf(this, other))))

    fun matches(row: T) = clauses.all { it.matches(row) }
}

infix fun <T, V> Field<T, V>.eq(value: V) = Where(listOf(Among(this, listOf(value), false)))

infix fun <T, V> Field<T, V>.neq(value: V) = Where(listOf(Among(this, listOf(value), true)))

infix fun <T, V> Field<T, V>.oneOf(values: Collection<V>) = Where(listOf(Among(this, values.toList(), false)))

infix fun <T, V> KProperty1<T, V>.eq(value: V) = asField() eq value

infix fun <T, V> KProperty1<T, V>.neq(value: V) = asField() neq value

infix fun <T, V> KProperty1<T, V>.oneOf(values: Collection<V>) = asField() oneOf values

infix fun <T> Field<T, out String?>.contains(text: String) = Where(listOf(Containing(this, text)))

@JvmName("containsValue")
infix fun <T, V : Value<String>> Field<T, out V?>.contains(text: String) = Where(listOf(Containing(Field<T, String?>(path) { get(it)?.value }, text)))

infix fun <T> KProperty1<T, String?>.contains(text: String) = asField() contains text

@JvmName("containsValueProperty")
infix fun <T, V : Value<String>> KProperty1<T, V?>.contains(text: String) = asField() contains text

fun <T> everything() = Where<T>(emptyList())

@PublishedApi
internal fun <T> KProperty1<T, *>.range(bound: Comparable<*>, above: Boolean, inclusive: Boolean, type: Class<*>, key: (T) -> Comparable<*>?) =
    Where(listOf(Range(listOf(name), bound, above, inclusive, type, key)))

inline infix fun <T, reified V : Comparable<*>> KProperty1<T, V?>.gt(value: V): Where<T> = range(value, true, false, V::class.java, ::get)

inline infix fun <T, reified V : Comparable<*>> KProperty1<T, V?>.lt(value: V): Where<T> = range(value, false, false, V::class.java, ::get)

inline fun <T, reified V : Comparable<*>> KProperty1<T, V?>.between(low: V, high: V): Where<T> =
    range(low, true, true, V::class.java, ::get) and range(high, false, false, V::class.java, ::get)

@JvmName("gtValue")
inline infix fun <T, reified P : Comparable<*>, V : Value<P>> KProperty1<T, V?>.gt(value: V): Where<T> = range(value.value, true, false, P::class.java) { get(it)?.value }

@JvmName("ltValue")
inline infix fun <T, reified P : Comparable<*>, V : Value<P>> KProperty1<T, V?>.lt(value: V): Where<T> = range(value.value, false, false, P::class.java) { get(it)?.value }

@JvmName("betweenValue")
inline fun <T, reified P : Comparable<*>, V : Value<P>> KProperty1<T, V?>.between(low: V, high: V): Where<T> =
    range(low.value, true, true, P::class.java) { get(it)?.value } and range(high.value, false, false, P::class.java) { get(it)?.value }

@JvmName("gtComparableValue")
inline infix fun <T, reified P : Comparable<*>, V> KProperty1<T, V?>.gt(value: V): Where<T> where V : Value<P>, V : Comparable<V> =
    range(value.value, true, false, P::class.java) { get(it)?.value }

@JvmName("ltComparableValue")
inline infix fun <T, reified P : Comparable<*>, V> KProperty1<T, V?>.lt(value: V): Where<T> where V : Value<P>, V : Comparable<V> =
    range(value.value, false, false, P::class.java) { get(it)?.value }

@JvmName("betweenComparableValue")
inline fun <T, reified P : Comparable<*>, V> KProperty1<T, V?>.between(low: V, high: V): Where<T> where V : Value<P>, V : Comparable<V> =
    range(low.value, true, true, P::class.java) { get(it)?.value } and range(high.value, false, false, P::class.java) { get(it)?.value }

private val nameable = Regex("""[\p{L}\p{Nl}_][\p{L}\p{Nl}\p{Nd}_]*""")

/**
 * A field's name goes into SQL as it is, so only a name Kotlin writes without backticks can be filtered, ranged or ordered on.
 */
private fun requireNameable(name: String) =
    require(nameable.matches(name)) { "`$name` can't be filtered, ranged or ordered on: a field needs a name you can write without backticks" }
