// WITH_STDLIB

import kotlin.coroutines.*
import kotlin.coroutines.intrinsics.*

// Every function here suspends once and goes on later. A reference has to
// pass that on, also where its type says that it returns Unit.

val log = StringBuilder()
var pending: (() -> Unit)? = null

suspend fun <T> pause(value: T): T = suspendCoroutineUninterceptedOrReturn { c ->
    pending = { c.resume(value) }
    COROUTINE_SUSPENDED
}

fun run(block: suspend () -> Any?) {
    block.startCoroutine(Continuation(EmptyCoroutineContext) { log.append(it.getOrThrow()).append(' ') })
    while (true) {
        val next = pending ?: break
        pending = null
        next()
    }
}

@JvmInline
value class Name(val text: String)

@JvmInline
value class Count(val n: Int)

class A(val n: Int) {
    suspend fun member(i: Int): String = pause("m$n$i")
    fun plain(i: Int) = "q$n$i"
    suspend fun nothing() { pause(1) }
}

suspend fun A.extension(i: Int): String = pause("e$n$i")
suspend fun text(i: Int): String { val x = pause(i); return "s$x" }
suspend fun unit() { pause(3) }
suspend fun defaults(i: Int, y: String = "d", vararg z: Int): String = pause("$i$y${z.size}")
suspend fun name(v: Name): Name = pause(Name(v.text + "!"))
suspend fun sameName(v: Name): Name = Name(v.text + "?")
suspend fun count(v: Count): Count = pause(Count(v.n + 1))
fun plain(i: Int) = "p$i"
fun plainDefault(i: Int, x: String = "x") = "$i$x"
fun plainUnit() {}
fun plainInt() = 4

suspend fun callUnit(f: suspend () -> Unit): Boolean { val r: Any? = f(); return r === Unit }
suspend fun call(f: suspend (Int) -> String) = f(5)
suspend fun callOrNull(f: (suspend (Int) -> String)?) = f?.invoke(5) ?: "none"
suspend fun callName(f: suspend (Name) -> Name) = f(Name("a")).text
suspend fun callCount(f: suspend (Count) -> Count) = f(Count(1)).n

class Converts(val p: (Int) -> String) { suspend fun go() = call(p) }

fun box(): String {
    run { call(::text) + call(::defaults) }
    run { callUnit(::unit) }
    run { callUnit(A(1)::nothing) }
    run { call(::plain) + call(::plainDefault) }
    run { callUnit(::plainUnit) }
    run { callUnit(::plainInt) }
    run { val a = A(7); call(a::member) + call(a::plain) + call(a::extension) }
    run { val f = A::member; val g = A::extension; f(A(1), 2) + g(A(3), 4) + f.invoke(A(5), 6) }
    run { var g: ((Int) -> String)? = null; val none = callOrNull(g); g = { "g$it" }; none + callOrNull(g) + callOrNull(null) }
    run { callName(::name) + callName(::sameName) + callCount(::count) }
    run { Converts { "k$it" }.go() }
    val expected = "s55d0 true true p55x true true m75q75e75 m12e34m56 noneg5none a!a?2 k5 "
    return if (log.toString() == expected) "OK" else "Fail: $log"
}
