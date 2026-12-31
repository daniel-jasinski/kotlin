package org.jetbrains.kotlin.direct

/*
 * The functions of the standard library that return a list, for one class of list.
 *
 * There `emptyList()`, `listOf(a)`, `listOf(a, b)` and `map` each have a class of their own. A call on a list then has
 * more classes than the JVM can inline, and goes through a search in a table. These take precedence in this package.
 */

private val NOTHING: List<Nothing> = ArrayList(0)
private val NOBODY: Set<Nothing> = HashSet(0)

internal fun <T> emptyList(): List<T> = NOTHING
internal fun <T> emptySet(): Set<T> = NOBODY
internal fun <K, V> emptyMap(): Map<K, V> = HashMap(0)
internal fun <T> listOf(): List<T> = emptyList()
internal fun <T> listOf(element: T): List<T> = ArrayList<T>(1).also { it.add(element) }
internal fun <T> listOf(vararg elements: T): List<T> = elements.toList()
internal fun <T : Any> listOfNotNull(element: T?): List<T> = if (element == null) emptyList() else listOf(element)
internal fun <T> List<T>?.orEmpty(): List<T> = this ?: emptyList()

internal fun <T> Array<out T>.toList(): List<T> {
    val to = ArrayList<T>(size)
    for (e in this) to.add(e)
    return to
}

internal fun <T> Collection<T>.toList(): List<T> = if (isEmpty()) emptyList() else ArrayList(this)

internal fun <T> List<T>.take(count: Int): List<T> = part(0, minOf(count, size))
internal fun <T> List<T>.drop(count: Int): List<T> = part(count, size)
internal fun <T> List<T>.dropLast(count: Int): List<T> = part(0, size - count)

private fun <T> List<T>.part(from: Int, to: Int): List<T> {
    if (from >= to) return emptyList()
    val part = ArrayList<T>(to - from)
    for (i in from until to) part.add(this[i])
    return part
}
