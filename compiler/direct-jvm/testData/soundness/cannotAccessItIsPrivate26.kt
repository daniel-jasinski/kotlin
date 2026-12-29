// K2: cannot access 'class A : Any': it is private in 'O'.
// FILE: a.kt
class O { private class A }
// FILE: use.kt
fun use() { O.A() }
