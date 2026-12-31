// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect class A<T>(v: T) { var value: T; fun up(t: T): T }
expect open class L() { fun <R> run(f: () -> R): R }
fun f() = A("x").let { it.value = "y"; it.up(it.value) }
fun g() = L().run { 3 }

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
open class B<T>(var value: T) { fun up(t: T): T = t }
actual class A<T> actual constructor(v: T) : B<T>(v)
open class M<Q> { fun <R> run(f: () -> R): R = f() }
actual open class L : M<Int>()
fun result(): String = f() + g()

fun box(): String = result().let { if (it == "y3") "OK" else it }
