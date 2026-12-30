// WITH_STDLIB
// MODULE: lib
// FILE: in2b1/P.java
package in2b1;
public class P { Object v; public P(Object v) { this.v = v; } @SuppressWarnings("unchecked") public <T> T getValueAs() { return (T) v; } }
// FILE: in2b3/P.java
package in2b3;
public class P { Object v; public P(Object v) { this.v = v; } @SuppressWarnings("unchecked") public <T> T getValueAs() { return (T) v; } }
// FILE: in2b4/P.java
package in2b4;
public class P { Object v; public P(Object v) { this.v = v; } @SuppressWarnings("unchecked") public <T> T getValueAs() { return (T) v; } }
// FILE: in2b5/P.java
package in2b5;
public class P { Object v; public P(Object v) { this.v = v; } @SuppressWarnings("unchecked") public <T> T getValueAs() { return (T) v; } }
// FILE: log.kt
package log
private val text = StringBuilder()
fun line(x: Any?) { text.append(x).append('\n') }
fun taken() = text.toString().also { text.clear() }
// MODULE: main(lib)
// FILE: ina1/main.kt
package ina1
interface G<T> { fun get(): T }
interface B<T : B<T>> { fun u(): T }
interface GB : B<GB> { fun g(): Int }
class H {
 private abstract inner class Base<T : B<T>> : B<T> { @Suppress("UNCHECKED_CAST") override fun u(): T = this as T }
 private inner class I : Base<GB>(), GB { override fun g() = 4 }
 fun m(): GB = I()
}
fun main() { println(H().m().u().g()) }
// FILE: ina1/log.kt
package ina1
fun println(x: Any?) = log.line(x)
// FILE: ina2/main.kt
package ina2
class H { abstract inner class Base<T>(val t: T); inner class I : Base<String>("a") }
fun main() { println(H().I().t) }
// FILE: ina2/log.kt
package ina2
fun println(x: Any?) = log.line(x)
// FILE: inb1/main.kt
package inb1
class P(val v: Any?) { @Suppress("UNCHECKED_CAST") fun <T> getValueAs(): T = v as T }
class K(val p: Map<String, P>) {
 val cache = mutableMapOf<String, Any?>()
 @Suppress("UNCHECKED_CAST")
 private fun <T : Any> orPut(key: String, value: () -> T?): T? = cache.getOrPut(key) { value() } as? T
 fun s(key: String, default: String?): String? = orPut(key) { p[key]?.getValueAs() } ?: default
}
fun main() { val k = K(mapOf("a" to P("x"))); println(k.s("a", "d")); println(k.s("b", "d")) }
// FILE: inb1/log.kt
package inb1
fun println(x: Any?) = log.line(x)
// FILE: inb3/main.kt
package inb3
class P(val v: Any?) { @Suppress("UNCHECKED_CAST") fun <T> getValueAs(): T = v as T }
fun <T> id(f: () -> T): T = f()
fun main() { val s: String? = id { P("a")?.getValueAs() }; println(s); val p: P? = P("b"); val t: String? = id { p?.getValueAs() }; println(t); val u: String? = p?.getValueAs(); println(u) }
// FILE: inb3/log.kt
package inb3
fun println(x: Any?) = log.line(x)
// FILE: inc1/main.kt
package inc1
import java.io.*
fun File.a(n: Int): List<String> { val r = BufferedReader(InputStreamReader(FileInputStream(this), Charsets.UTF_8)); return r.useLines { lines: Sequence<String> -> val l = lines.take(n).toList(); l.takeLast(l.size - 1) } }
class An(val name: String?, val value: Any?)
inline fun <reified T> List<An>.f(name: String): T? { return find { it.name == name }?.value as T? }
fun List<An>.g(): String? { return f<String>("a") }
fun main() { println(listOf(An("a", "b")).g()) }
// FILE: inc1/log.kt
package inc1
fun println(x: Any?) = log.line(x)
// FILE: in3a1/main.kt
package in3a1
interface B<T : B<T>> { fun u(): T }
class H<Q>(val q: Q) { abstract inner class Base<T>(val t: T) { fun k() = q }; inner class I : Base<String>("a"); inner class J : Base<List<Q>>(listOf(q)) }
fun main() { println(H(1).I().t); println(H(1).J().t); println(H(1).J().k()) }
// FILE: in3a1/log.kt
package in3a1
fun println(x: Any?) = log.line(x)
// FILE: in3a2/main.kt
package in3a2
class H { abstract inner class Base<T>(t: Int) { var v: T? = null }; inner class I : Base<String>(1); inner class J : Base<Int?>(1) }
fun main() { val i = H().I(); i.v = "s"; println(i.v?.length); val j = H().J(); j.v = 3; println(j.v) }
// FILE: in3a2/log.kt
package in3a2
fun println(x: Any?) = log.line(x)
// FILE: in3a6/main.kt
package in3a6
class H { open inner class Base<T>(t: Int) { open fun g(): T? = null }; fun k() = object : Base<String>(1) { override fun g() = "z" } ; fun l(): Base<Int> = object : Base<Int>(1) {} }
fun main() { println(H().k().g()); println(H().l().g()) }
// FILE: in3a6/log.kt
package in3a6
fun println(x: Any?) = log.line(x)
// FILE: in4d5/main.kt
package in4d5
fun <K, V> Map<K, V>.q(k: Any?): V? = values.first()
fun <A, B> p(a: A, b: B): Pair<A, B> = a to b
fun main() { val m = mapOf(1 to "x"); val r = p(m.q(1)!!, m.q(2)!!); println(r.first.length + r.second.length)
 val s: Pair<String, Int> = p(m.q(1)!!, 3)
 println(s) }
// FILE: in4d5/log.kt
package in4d5
fun println(x: Any?) = log.line(x)
// FILE: in4d7/main.kt
package in4d7
fun <T> f(): T? = null
fun h(a: () -> String) = a()
fun main() { try { println(h { f()!! }) } catch (e: NullPointerException) { println("n") }; val c: () -> String = { f()!! }
 fun r(): String = f()!!
 fun q(): String { return f()!! }
 println(listOf(1).map { "" + it }.let { l -> l.firstOrNull()!! }) }
// FILE: in4d7/log.kt
package in4d7
fun println(x: Any?) = log.line(x)
// FILE: in4d8/main.kt
package in4d8
fun <T> f(t: T?): T? = t
fun <T> T.ext(): T = this
fun main() { println(f("a")!!.ext().length); println(listOf(f(1)!!, f(2L)!!)); val b = if (true) f("s")!! else f(null)!!; println(b) }
// FILE: in4d8/log.kt
package in4d8
fun println(x: Any?) = log.line(x)
// FILE: in4d9/main.kt
package in4d9
fun <T> f(t: T?): T? = t
fun main() { val s: String? = "q"; println(listOf(f(s)!!).map { it.length }); println(maxOf(f(1)!!, 2)); println(buildList { add(f("b")!!) }) }
// FILE: in4d9/log.kt
package in4d9
fun println(x: Any?) = log.line(x)
// FILE: in4e1/main.kt
package in4e1
class B<T>(var v: T?) { fun g() = v!!; fun h(): List<T & Any> = listOf(v!!); fun <R> m(f: (T & Any) -> R): R = f(v!!) }
fun main() { println(B("a").g()); println(B(1).h()); println(B("ab").m { it.length }) }
// FILE: in4e1/log.kt
package in4e1
fun println(x: Any?) = log.line(x)
// FILE: in4e2/main.kt
package in4e2
fun <T> f(x: List<T?>): List<T & Any> = x.map { it!! }
fun <T> g(x: List<T?>) = x.map { it!! }
fun main() { println(f(listOf(1))); println(g(listOf("a"))[0].length) }
// FILE: in4e2/log.kt
package in4e2
fun println(x: Any?) = log.line(x)
// FILE: in4e3/main.kt
package in4e3
fun <T> f(t: T?): T? = t
fun main() { val x: Long = f(1)!!; println(x) }
// FILE: in4e3/log.kt
package in4e3
fun println(x: Any?) = log.line(x)
// FILE: in4e5/main.kt
package in4e5
fun <T> f(g: () -> T?): T? = g()
fun <T> k(l: T) = l
fun main() { println(k(f { "a" }!!).length); println(k(f { 1 }!!) + 1) ; val x: CharSequence = k(f { "a" }!!); println(x) }
// FILE: in4e5/log.kt
package in4e5
fun println(x: Any?) = log.line(x)
// FILE: in2a1/main.kt
package in2a1
import java.util.*
fun main() { val s: String? = Optional.of("1").let { p -> run { q() } }; println(s) }
fun <T> q(): T? = null
// FILE: in2a1/log.kt
package in2a1
fun println(x: Any?) = log.line(x)
// FILE: in2b1/main.kt
package in2b1
class K(val p: Map<String, P>) {
 val cache = mutableMapOf<String, Any?>()
 @Suppress("UNCHECKED_CAST")
 private fun <T : Any> orPut(key: String, value: () -> T?): T? = cache.getOrPut(key) { value() } as? T
 fun s(key: String, default: String?): String? = orPut(key) { p[key]?.getValueAs() } ?: default
}
fun main() { val k = K(mapOf("a" to P("x"))); println(k.s("a", "d")); println(k.s("b", "d")) }
// FILE: in2b1/log.kt
package in2b1
fun println(x: Any?) = log.line(x)
// FILE: in2b3/main.kt
package in2b3
fun <T> id(f: () -> T): T = f()
fun main() { val p: P? = P("b"); val t: String? = id { p?.getValueAs() }; println(t); val u: String? = p?.getValueAs(); println(u); val w: String = id { p!!.getValueAs() }; println(w) }
// FILE: in2b3/log.kt
package in2b3
fun println(x: Any?) = log.line(x)
// FILE: in2b4/main.kt
package in2b4
fun <T : Any> id(f: () -> T?): T? = f()
fun main() { val p: P? = P("b"); val t: String? = id { p?.getValueAs() }; println(t); val x: String = id { p?.getValueAs() } ?: "k"; println(x); val y = id { p?.getValueAs() } ?: "k"; println(y) }
// FILE: in2b4/log.kt
package in2b4
fun println(x: Any?) = log.line(x)
// FILE: in2b5/main.kt
package in2b5
fun <T : Any> id(f: () -> T?): T? = f()
fun main() { val p: P? = P("b"); val y = id { p?.getValueAs() }; println(y) }
// FILE: in2b5/log.kt
package in2b5
fun println(x: Any?) = log.line(x)
// FILE: in2c1/main.kt
package in2c1
class An(val name: String?, val value: Any?)
inline fun <reified T> List<An>.f(name: String): T? { return find { it.name == name }?.value as T? }
class D(val a: String, val b: Int)
fun List<An>.g() = D(f("a")!!, f("b")!!)
fun main() { println(listOf(An("a", "b"), An("b", 3)).g().let { it.a + it.b }) }
// FILE: in2c1/log.kt
package in2c1
fun println(x: Any?) = log.line(x)
// FILE: in2c2/main.kt
package in2c2
class An(val name: String?, val value: Any?)
inline fun <reified T> List<An>.f(name: String): T? { return find { it.name == name }?.value as T? }
class D(val a: String?, val b: Any)
fun List<An>.g() = D(f("a")!!, f("b")!!)
fun main() { println(listOf(An("a", "b"), An("b", 3)).g().let { "" + it.a + it.b }); val x: String = listOf(An("a", "b")).f("a")!!; println(x); println(listOf(1).map<Int, String> { listOf(An("a", "b")).f("a")!! }) }
// FILE: in2c2/log.kt
package in2c2
fun println(x: Any?) = log.line(x)
// FILE: in2d4/main.kt
package in2d4
fun <T> f(t: T? = null): T? = t
fun <T> k(a: T, b: T): T = b
fun main() { val x = k("a", f("b")!!); println(x.length); val y = k("a", f(null as String?) ?: "c"); println(y.length); println(k(1, f(2)!!)) }
// FILE: in2d4/log.kt
package in2d4
fun println(x: Any?) = log.line(x)
// FILE: box.kt
private fun gives(name: String, expected: String, run: () -> Unit): String {
    run()
    val got = log.taken()
    return if (got == expected) "" else "$name: $got"
}

fun box(): String {
    val failed =
        gives("ina1", "4\n") { ina1.main() } +
        gives("ina2", "a\n") { ina2.main() } +
        gives("inb1", "x\nd\n") { inb1.main() } +
        gives("inb3", "a\nb\nb\n") { inb3.main() } +
        gives("inc1", "b\n") { inc1.main() } +
        gives("in3a1", "a\n[1]\n1\n") { in3a1.main() } +
        gives("in3a2", "1\n3\n") { in3a2.main() } +
        gives("in3a6", "z\nnull\n") { in3a6.main() } +
        gives("in4d5", "2\n(x, 3)\n") { in4d5.main() } +
        gives("in4d7", "n\n1\n") { in4d7.main() } +
        gives("in4d8", "1\n[1, 2]\ns\n") { in4d8.main() } +
        gives("in4d9", "[1]\n2\n[b]\n") { in4d9.main() } +
        gives("in4e1", "a\n[1]\n2\n") { in4e1.main() } +
        gives("in4e2", "[1]\n1\n") { in4e2.main() } +
        gives("in4e3", "1\n") { in4e3.main() } +
        gives("in4e5", "1\n2\na\n") { in4e5.main() } +
        gives("in2a1", "null\n") { in2a1.main() } +
        gives("in2b1", "x\nd\n") { in2b1.main() } +
        gives("in2b3", "b\nb\nb\n") { in2b3.main() } +
        gives("in2b4", "b\nb\nb\n") { in2b4.main() } +
        gives("in2b5", "b\n") { in2b5.main() } +
        gives("in2c1", "b3\n") { in2c1.main() } +
        gives("in2c2", "b3\nb\n[b]\n") { in2c2.main() } +
        gives("in2d4", "1\n1\n2\n") { in2d4.main() }
    return failed.ifEmpty { "OK" }
}
