// K2: 'public' subclass exposes its 'private-in-file' supertype 'A'.
// FILE: a.kt
private open class A
// FILE: use.kt
class B : A()
