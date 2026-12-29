// K2: cannot access 'fun fun A(function: () -> Unit): A': it is private in file.
// FILE: a.kt
private fun interface A { fun f() }
// FILE: use.kt
fun use() { A { } }
