// LANGUAGE: +MultiPlatformProjects
// The platform has a declaration that common code does not see. Its code keeps the meaning that it has without it.

// MODULE: common
// FILE: common.kt
package p
expect class C() { fun m(x: Int = 3): Int; val p: Int; var q: String }
fun f() = C().run { q = "z"; m() + p + m(4) } 
fun g() = C::m
fun h() = C::p.get(C())

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual class C { actual fun m(x: Int) = x; actual val p get() = 2; actual var q: String = ""; fun m(x: Long) = 9L; fun m() = 5 }
fun result(): String = "${f()}${g()(C(), 1)}${h()}"

fun box(): String = result().let { if (it == "32512") "OK" else it }
