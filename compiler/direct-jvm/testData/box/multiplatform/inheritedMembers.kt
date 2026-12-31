// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
interface S { fun a(): Int; val b: Int get() = 2 }
expect class C() : S
expect open class D() : S { override fun a(): Int }
class F : D()
fun f() = C().a() + C().b + D().a() + F().a()

// MODULE: jvm()()(common)
// FILE: jvm.kt
package p
actual class C : S { override fun a() = 1; override val b = 5 }
actual open class D : S { actual override fun a() = 7 }
fun result(): String = f().toString()

fun box(): String = result().let { if (it == "20") "OK" else it }
