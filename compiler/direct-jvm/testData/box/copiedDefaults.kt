// WITH_STDLIB
// FILE: log.kt
package log
private val text = StringBuilder()
fun line(x: Any?) { text.append(x).append('\n') }
fun taken() = text.toString().also { text.clear() }
// FILE: pra4/main.kt
package pra4
open class Tok protected constructor(val i: Int) { constructor() : this(2) }
inline fun f() = object : Tok(3) {}.i
inline fun g() = object : Tok() {}.i
fun main() { println(f()); println(g()) }
// FILE: pra4/log.kt
package pra4
fun println(x: Any?) = log.line(x)
// FILE: prb2/main.kt
package prb2
suspend inline fun f(a: Int, setup: Int.() -> Unit = {}): Int { a.setup(); return one(a) }
suspend fun g(): Int { var x = 0; f(3) { x += this }; f(4); return x + f(5) + f(6) { println(one(this)) } }
fun main() { println(run1 { g() }) }
fun <T> run1(b: suspend () -> T): T { var r: Result<T>? = null; with(kotlin.coroutines.Continuation<T>(kotlin.coroutines.EmptyCoroutineContext) { r = it }) { (b as (kotlin.coroutines.Continuation<T>) -> Any?).invoke(this).let { x -> if (r == null) r = Result.success(x as T) } }; return r!!.getOrThrow() }
suspend fun one(i: Int): Int = i + 0
// FILE: prb2/log.kt
package prb2
fun println(x: Any?) = log.line(x)
// FILE: prb3/main.kt
package prb3
suspend inline fun f(a: Int, s: (Int) -> Int = { it + 1 }, noinline t: () -> Int = { 5 }): Int = s(a) + one(a) + t()
fun main() { println(run1 { f(1) }); println(run1 { f(1, { it }) }); println(run1 { f(1) { 9 } }) }
fun <T> run1(b: suspend () -> T): T { var r: Result<T>? = null; with(kotlin.coroutines.Continuation<T>(kotlin.coroutines.EmptyCoroutineContext) { r = it }) { (b as (kotlin.coroutines.Continuation<T>) -> Any?).invoke(this).let { x -> if (r == null) r = Result.success(x as T) } }; return r!!.getOrThrow() }
suspend fun one(i: Int): Int = i + 0
// FILE: prb3/log.kt
package prb3
fun println(x: Any?) = log.line(x)
// FILE: prb6/main.kt
package prb6
class K { suspend inline fun <reified T> f(a: List<Any>, crossinline s: (T) -> String = { it.toString() }): List<String> { one(1); return a.map { s(it as T) } } }
fun main() { println(run1 { K().f<Int>(listOf(1)) }) }
fun <T> run1(b: suspend () -> T): T { var r: Result<T>? = null; with(kotlin.coroutines.Continuation<T>(kotlin.coroutines.EmptyCoroutineContext) { r = it }) { (b as (kotlin.coroutines.Continuation<T>) -> Any?).invoke(this).let { x -> if (r == null) r = Result.success(x as T) } }; return r!!.getOrThrow() }
suspend fun one(i: Int): Int = i + 0
// FILE: prb6/log.kt
package prb6
fun println(x: Any?) = log.line(x)
// FILE: prc1/main.kt
package prc1
@Deprecated("a", level = DeprecationLevel.HIDDEN) class Z
class A(val i: Int, val s: String = "x") { @Deprecated("b", level = DeprecationLevel.HIDDEN) constructor(i: Int = 1) : this(i, "h"); constructor(l: Long) : this(l.toInt()) }
fun main() { println(A(1).s); println(A(2L).s); println(A::class.java.declaredConstructors.map { it.toString() + it.isSynthetic + it.annotations.toList().size }.sorted()) }
fun <T> run1(b: suspend () -> T): T { var r: Result<T>? = null; with(kotlin.coroutines.Continuation<T>(kotlin.coroutines.EmptyCoroutineContext) { r = it }) { (b as (kotlin.coroutines.Continuation<T>) -> Any?).invoke(this).let { x -> if (r == null) r = Result.success(x as T) } }; return r!!.getOrThrow() }
suspend fun one(i: Int): Int = i + 0
// FILE: prc1/log.kt
package prc1
fun println(x: Any?) = log.line(x)
// FILE: prc7/main.kt
package prc7
class A(val i: Int, val k: Int) { @Deprecated("b", level = DeprecationLevel.HIDDEN) constructor(j: Int) : this(j, 1); constructor(j: Int, s: String = "") : this(j + 1, 2) }
fun main() { println(A(3).i) }
fun <T> run1(b: suspend () -> T): T { var r: Result<T>? = null; with(kotlin.coroutines.Continuation<T>(kotlin.coroutines.EmptyCoroutineContext) { r = it }) { (b as (kotlin.coroutines.Continuation<T>) -> Any?).invoke(this).let { x -> if (r == null) r = Result.success(x as T) } }; return r!!.getOrThrow() }
suspend fun one(i: Int): Int = i + 0
// FILE: prc7/log.kt
package prc7
fun println(x: Any?) = log.line(x)
// FILE: prd1/main.kt
package prd1
@JvmInline value class V(val i: Int)
interface I<T> { fun a(v: V): T; fun b(v: V, w: V?): V; fun c(x: List<V>, v: V) {}; fun dd(q: V, r: V, s: V) = 1; fun e(a: String, q: V): V; fun f(a: Int, b: Int, q: V?): V? }
open class J : I<Int> { override fun a(v: V) = v.i; override fun b(v: V, w: V?) = v; override fun c(x: List<V>, v: V) { println(v) }; override fun dd(q: V, r: V, s: V) = 2; override fun e(a: String, q: V) = q; override fun f(a: Int, b: Int, q: V?) = q }
fun main() { val i: I<Int> = J(); println(i.a(V(1))); println(i.b(V(1), null)); i.c(listOf(), V(3)); println(i.dd(V(1), V(1), V(2))); println(i.e("", V(4))); println(i.f(1, 2, null)); println(J::class.java.declaredMethods.map { it.name }.sorted()) }
fun <T> run1(b: suspend () -> T): T { var r: Result<T>? = null; with(kotlin.coroutines.Continuation<T>(kotlin.coroutines.EmptyCoroutineContext) { r = it }) { (b as (kotlin.coroutines.Continuation<T>) -> Any?).invoke(this).let { x -> if (r == null) r = Result.success(x as T) } }; return r!!.getOrThrow() }
suspend fun one(i: Int): Int = i + 0
// FILE: prd1/log.kt
package prd1
fun println(x: Any?) = log.line(x)
// FILE: pre1/main.kt
package pre1
import java.nio.channels.*
class S : java.nio.channels.spi.AbstractInterruptibleChannel() { override fun implCloseChannel() { println("c") } }
fun main() { S().close(); println(SocketChannel.open().also { it.close() }.isOpen) }
fun <T> run1(b: suspend () -> T): T { var r: Result<T>? = null; with(kotlin.coroutines.Continuation<T>(kotlin.coroutines.EmptyCoroutineContext) { r = it }) { (b as (kotlin.coroutines.Continuation<T>) -> Any?).invoke(this).let { x -> if (r == null) r = Result.success(x as T) } }; return r!!.getOrThrow() }
suspend fun one(i: Int): Int = i + 0
// FILE: pre1/log.kt
package pre1
fun println(x: Any?) = log.line(x)
// FILE: prf1/main.kt
package prf1
fun main() { println(g<List<Int>>()); println(h<String>()) }
inline fun <reified T : Any> g() = arrayOfNulls<T>(1).javaClass.name + T::class.java.name
inline fun <reified A : Any> h() = g<A>() + mapOf(1 to "a").values.filterIsInstance<A>() + enumOrNull<A>()
inline fun <reified A> enumOrNull() = A::class.simpleName
fun <T> run1(b: suspend () -> T): T { var r: Result<T>? = null; with(kotlin.coroutines.Continuation<T>(kotlin.coroutines.EmptyCoroutineContext) { r = it }) { (b as (kotlin.coroutines.Continuation<T>) -> Any?).invoke(this).let { x -> if (r == null) r = Result.success(x as T) } }; return r!!.getOrThrow() }
suspend fun one(i: Int): Int = i + 0
// FILE: prf1/log.kt
package prf1
fun println(x: Any?) = log.line(x)
// FILE: box.kt
private fun gives(name: String, expected: String, run: () -> Unit): String {
    run()
    val got = log.taken()
    return if (got == expected) "" else "$name: $got"
}

fun box(): String {
    val failed =
        gives("pra4", "3\n2\n") { pra4.main() } +
        gives("prb2", "6\n14\n") { prb2.main() } +
        gives("prb3", "8\n7\n12\n") { prb3.main() } +
        gives("prb6", "[1]\n") { prb6.main() } +
        gives("prc1", "x\nx\n[public prc1.A(int)true1, public prc1.A(int,int,kotlin.jvm.internal.DefaultConstructorMarker)true0, public prc1.A(int,java.lang.String)false0, public prc1.A(int,java.lang.String,int,kotlin.jvm.internal.DefaultConstructorMarker)true0, public prc1.A(long)false0]\n") { prc1.main() } +
        gives("prc7", "4\n") { prc7.main() } +
        gives("prd1", "1\nV(i=1)\nV(i=3)\n2\nV(i=4)\nnull\n[a-RKGBrRk, a-RKGBrRk, b-ImYYu1k, c-TydEQ6w, dd--Rx-dvI, e-g8SxXno, f-9gIH8WY]\n") { prd1.main() } +
        gives("pre1", "c\nfalse\n") { pre1.main() } +
        gives("prf1", "[Ljava.util.List;java.util.List\n[Ljava.lang.String;java.lang.String[a]String\n") { prf1.main() }
    return failed.ifEmpty { "OK" }
}
