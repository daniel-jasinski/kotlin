// LANGUAGE: +MultiPlatformProjects
// The platform has a declaration that common code does not see. Its code keeps the meaning that it has without it.

// MODULE: common
// FILE: common.kt
package p
expect class C() { fun m(x: Int = 3): Int }
fun f() = C().m()

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual class C { actual fun m(x: Int) = x; fun m() = 5 }
fun result(): String = "${f()}"

fun box(): String = result().let { if (it == "3") "OK" else it }
