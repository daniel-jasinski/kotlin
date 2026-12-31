// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect class Box(v: Int) { val v: Int; fun twice(): Int; class In { fun x(): String } }
fun f(b: Box) = b.v + b.twice()
fun g(i: Box.In) = i.x()

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual class Box actual constructor(actual val v: Int) { actual fun twice() = v * 2; actual class In { actual fun x() = "in" } }
fun result(): String = "${f(Box(4))} ${g(Box.In())}"

fun box(): String = result().let { if (it == "12 in") "OK" else it }
