// K2: 'public' property exposes its 'private-in-file' type 'A'.
// FILE: a.kt
private open class A
// FILE: use.kt
val x = object : A() {}
