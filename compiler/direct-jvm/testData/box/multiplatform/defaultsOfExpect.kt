// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
val base = 5
expect fun add(a: Int, b: Int = a + base, c: () -> Int = { b }): Int
expect class K(x: Int = 3) { val x: Int; fun m(y: Int = x): Int }
fun f() = add(1) + add(1, 2) + K().m() + K(7).m(1)

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual fun add(a: Int, b: Int, c: () -> Int): Int = a + b + c()
actual class K actual constructor(actual val x: Int) { actual fun m(y: Int) = x * 10 + y }
fun result(): String = "${f()} ${add(2)} ${K().m()}"

fun box(): String = result().let { if (it == "122 16 33") "OK" else it }
