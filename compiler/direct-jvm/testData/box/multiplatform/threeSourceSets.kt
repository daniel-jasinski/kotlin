// LANGUAGE: +MultiPlatformProjects

// MODULE: common
// FILE: common.kt
package p
expect fun a(): String
expect class C { fun z(): String }
fun useA(c: C) = a() + c.z()

// MODULE: mid()()(common)
// FILE: mid.kt
package p
actual fun a() = "a" + b()
expect fun b(): String
fun m(c: C) = c.z() + b()

// MODULE: jvm()()(mid)
// FILE: jvm.kt
package p
actual fun b() = "b"
actual class C { actual fun z() = "z" }
fun result(): String = useA(C()) + m(C())

fun box(): String = result().let { if (it == "abzzb") "OK" else it }
