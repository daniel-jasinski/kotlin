// LANGUAGE: +MultiPlatformProjects
// The platform has a declaration that common code does not see. Its code keeps the meaning that it has without it.

// MODULE: common
// FILE: common.kt
package p
fun String.e(x: Any?) = "a"
fun g() = "".e(1)
val list = listOf(1, 2).let { it.e2() }
fun <T> Iterable<T>.e2() = "iter"

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
fun String.e(x: Int) = "b"
fun <T> List<T>.e2() = "list"
fun result(): String = g() + list + "".e(1) + listOf(1).e2()

fun box(): String = result().let { if (it == "aiterblist") "OK" else it }
