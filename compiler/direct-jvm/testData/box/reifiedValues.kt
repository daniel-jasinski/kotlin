// WITH_STDLIB
// FILE: lib.kt
package lib

// In the code of an inline function a value of a reified type is an object of any class. Only the caller takes it for more.
val values: Map<String, Any?> = mapOf("int" to 1, "long" to 2L, "text" to "s", "null" to null)
@Suppress("UNCHECKED_CAST") fun <A> raw(key: String, c: Class<A>): A = values[key] as A
@Suppress("UNCHECKED_CAST") fun <A> rawOrNull(key: String): A? = values[key] as A?

inline fun <reified T> direct(key: String): T = raw(key, T::class.java)
inline fun <reified T> elvis(key: String): T = rawOrNull<T>(key) ?: throw NoSuchElementException(T::class.simpleName)
inline fun <reified T> nested(key: String): T = elvis<T>(key)
inline fun <reified T> kept(key: String, first: T): T { var x = first; x = raw(key, T::class.java); return x }
inline fun <reified T> chosen(key: String, c: Boolean, other: T): T = if (c) raw(key, T::class.java) else other
inline fun <reified T> shown(key: String): String { val x = raw(key, T::class.java); return "" + x + x.toString() + x.hashCode() }
inline fun <reified T> listed(key: String): List<T> = listOf(raw(key, T::class.java))
inline fun <reified T> captured(key: String): () -> T { val x = raw(key, T::class.java); return { x } }
inline fun <reified T> given(key: String, f: (T) -> String): String = f(raw(key, T::class.java))
inline fun <reified T> array(key: String): Array<T> = arrayOf(raw(key, T::class.java))
inline fun <reified T> cast(key: String): T = values[key] as T
inline fun <reified T> equal(a: T, b: T): Boolean = a == b
inline fun <reified T : Comparable<T>> less(a: T, b: T): Boolean = a < b

// FILE: main.kt
import lib.*

fun fails(b: () -> Unit): String = try { b(); "no" } catch (e: Exception) { e.javaClass.simpleName }

fun box(): String {
    if (direct<Float>("int") + 1 != 2f || elvis<Float>("int") != 1f || nested<Double>("long") != 2.0) return "fail: result"
    if (kept<Float>("int", 5f) != 1f || chosen("long", true, 5) != 2 || chosen("long", false, 5) != 5) return "fail: variable"
    if (shown<Float>("int") != "111" || shown<String>("int") != "111") return "fail: text"
    if (listed<Float>("int").toString() != "[1]" || listed<String>("long").toString() != "[2]") return "fail: list"
    if (captured<Float>("int")() + 1 != 2f || given<Float>("int") { "" + it } != "1.0") return "fail: lambda"
    direct<String>("int")
    if (fails { captured<String>("int") } != "no" || fails { direct<String>("int").length } != "ClassCastException") return "fail: use"
    if (fails { given<String>("int") { "x" } } != "ClassCastException") return "fail: parameter"
    if (fails { array<Float>("int") } != "ArrayStoreException" || array<Int>("int")[0] != 1) return "fail: array"
    if (fails { cast<Float>("int") } != "ClassCastException" || cast<Int>("int") != 1) return "fail: cast"
    if (fails { nested<Int>("null") } != "NoSuchElementException") return "fail: null"
    if (!equal(Float.NaN, Float.NaN) || equal(0.0, -0.0) || equal<Any>(1, 1L) || !less(-0.0, 0.0) || less(Float.NaN, 1f)) return "fail: comparison"
    return "OK"
}
