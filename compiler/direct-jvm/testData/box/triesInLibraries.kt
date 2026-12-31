// WITH_STDLIB
// MODULE: lib
// FILE: lib.kt
package lib
@JvmInline value class R<out V>(val v: Any?)
inline fun <T, V> T.run2(block: T.() -> V): R<V> = try { R(block()) } catch (e: Throwable) { R(e) }
inline fun <V, U> R<V>.mapC(transform: (Any?) -> U): R<U> = when { v != 3 -> run2 { transform(v) }; else -> R(v) }
inline fun <V> viaResult(x: V, f: (V) -> V): Any? = x.runCatching { f(this) }.getOrElse { it.message }
inline fun <V> viaLet(x: V, f: (V) -> V): Any? = x.let { try { f(it) } catch (e: Exception) { e.message } }
inline fun viaPrimitive(x: Long, f: (Long) -> Long): Any? = idTry(x + 1, f)
inline fun idTry(x: Long, f: (Long) -> Long): Any? { try { return f(x) } catch (e: Exception) { return e.message } finally { log.append("fin ") } }
inline fun viaUse(x: java.io.StringReader, f: (java.io.StringReader) -> Int): Int = x.use { f(it) }
class C(val n: Int) { inline fun guarded(f: (Int) -> Int): Any? = try { f(n) } catch (e: Exception) { e.message }
  inline fun twice(f: (Int) -> Int): Any? = guarded(f).toString() + C(n + 1).guarded(f) }
inline fun <T : Any> safe(x: T?, f: (T) -> T): Any? = x?.run2(f)?.v
inline fun many(xs: List<Int>, f: (Int) -> Int): List<Any?> = xs.map { it.run2(f).v }
val log = StringBuilder()
// MODULE: main(lib)
// FILE: main.kt
import lib.*
fun same(a: Any?, b: Any?) { if (a != b) log.append("$a is not $b\n") }
fun bad(x: Any?): Nothing = throw IllegalStateException("bad $x")
fun box(): String {
    val x = R<Int>(10)
    same(R<Int>(30), x.mapC { (it as Int) + 20 })
    same("java.lang.IllegalStateException: bad 1", x.mapC<Int, Int> { bad(1) }.v.toString())
    same(4, viaResult(3) { it + 1 }); same("bad 3", viaResult(3) { bad(it) })
    same(4, viaLet(3) { it + 1 }); same("bad 3", viaLet(3) { bad(it) })
    same(5L, viaPrimitive(3) { it + 1 }); same("bad 4", viaPrimitive(3) { bad(it) })
    same(97, viaUse(java.io.StringReader("abc")) { it.read() })
    same("67", C(5).twice { it + 1 }); same("bad 5bad 6", C(5).twice { bad(it) })
    same("ab", safe("a") { it + "b" }); same(null, safe<String>(null) { it })
    same(listOf(2, 3), many(listOf(1, 2)) { it + 1 })
    same(1, C(1).guarded { a -> C(a - 1).guarded { b -> if (b > 0) bad(b) else a }.hashCode() })
    return if (log.toString() == "fin fin ") "OK" else log.toString()
}
