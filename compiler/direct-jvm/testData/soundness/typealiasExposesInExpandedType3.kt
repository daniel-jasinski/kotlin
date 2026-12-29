// K2: 'public' typealias exposes 'private-in-file' in expanded type 'A'.
// FILE: a.kt
private class A
typealias B = A
// FILE: use.kt
fun use() { B() }
