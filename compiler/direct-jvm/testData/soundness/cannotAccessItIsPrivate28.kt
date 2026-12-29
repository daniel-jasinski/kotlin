// K2: cannot access 'annotation class A : Annotation': it is private in file.
// FILE: a.kt
private annotation class A
// FILE: use.kt
fun use() { A() }
