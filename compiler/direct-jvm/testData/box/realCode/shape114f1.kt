// FILE: a.kt
private fun f() = 1
internal fun g() = f()
fun box() = if (g() == 1) "OK" else "no"
// FILE: b.kt
private fun f() = 2
