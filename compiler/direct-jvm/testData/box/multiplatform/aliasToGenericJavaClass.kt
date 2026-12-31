// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect class A<E>() { fun add(e: E): Boolean; val size: Int; fun get(i: Int): E }
fun f(a: A<Int>): Int { a.add(4); return a.size + a.get(0) }

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual typealias A<E> = java.util.ArrayList<E>
fun result(): String = "${f(A<Int>())}"

fun box(): String = result().let { if (it == "5") "OK" else it }
