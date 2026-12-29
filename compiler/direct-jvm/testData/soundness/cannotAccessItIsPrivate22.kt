// K2: cannot access 'fun a(): Int': it is private in file.
// FILE: a.kt
private fun a() = 1
// FILE: use.kt
fun use() { a() }
