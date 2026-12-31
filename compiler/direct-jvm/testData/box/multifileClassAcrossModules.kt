// WITH_STDLIB
// MODULE: lib
// FILE: a.kt
@file:JvmName("Kit")
@file:JvmMultifileClass

package kit

import kotlin.reflect.typeOf

@JvmInline
value class Name(val text: String)

private var count = 0
private fun next() = ++count

fun counted(name: Name, times: Int = 2) = name.text.repeat(times) + next()

val shared: String by lazy { "shared" + next() }

var guarded = 1
    private set

fun guard() { guarded += next() }

@PublishedApi internal fun published(x: Int) = x * 2
@PublishedApi internal var state = 5

fun call(f: () -> Int) = f()

inline fun twice(crossinline f: () -> Int): Int = call { published(f()) } + call { 1 } + state

inline fun later(crossinline f: () -> Unit): Runnable = object : Runnable {
    override fun run() { f(); state++ }
}

inline fun <reified T> named(noinline make: () -> T = { throw IllegalStateException() }) = typeOf<T>().toString() + make.hashCode().let { "" }

suspend inline fun waiting(f: () -> Int) = f() + pause()

suspend fun pause() = 1

// FILE: b.kt
@file:JvmName("Kit")
@file:JvmMultifileClass

package kit

private var count = 100
private fun next() = ++count

fun other() = "other" + next()

const val LIMIT = 7

fun String.shout(vararg marks: Char) = uppercase() + marks.concatToString()

// MODULE: main(lib)
// FILE: main.kt
package main

import kit.*
import kotlin.coroutines.*

fun box(): String {
    val first = counted(Name("a")) + counted(Name("b"), 1) + shared + other() + "x".shout('!', '?')
    if (first != "aa1b2shared3other101X!?") return first
    guard()
    if (guarded != 5) return "guarded $guarded"
    if (twice { 3 } != 12) return "twice"
    var ran = 0
    later { ran += LIMIT }.run()
    if (ran != 7) return "ran $ran"
    if (twice { 3 } != 13) return "state"
    if ("List" !in named<List<Int>> { listOf(1) }) return named<List<Int>>()
    var result = 0
    suspend { waiting { LIMIT } }.startCoroutine(Continuation(EmptyCoroutineContext) { result = it.getOrThrow() })
    if (result != 8) return "suspend $result"
    if (Class.forName("kit.Kit").declaredMethods.any { it.name.startsWith("next") }) return "private member in the shared class"
    return "OK"
}
