// K2: conflicting overloads
// FILE: a.kt
private class A
// FILE: use.kt
fun A() = 1
fun use() { A() }
