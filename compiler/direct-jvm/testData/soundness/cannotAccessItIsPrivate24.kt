// K2: cannot access 'class A : Any': it is private in file.
// FILE: a.kt
private class A { constructor(i: Int) }
// FILE: use.kt
fun use() { A(1) }
