// K2: conflicting overloads
// FILE: a.kt
private class A
fun A() = 1
// FILE: use.kt
fun use() { A() }
